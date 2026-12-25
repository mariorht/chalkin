"""
Sessions router - CRUD for climbing sessions.
"""
from typing import List, Optional
from datetime import date, datetime, timezone
from fastapi import APIRouter, Depends, HTTPException, Response, status, Query
from sqlalchemy.orm import Session
from sqlalchemy import func, or_, and_

from app.db.base import get_db
from app.core.deps import get_current_user
from app.models.user import User
from app.models.gym import Gym
from app.models.board import Discipline
from app.models.grade import Grade
from app.models.session import Session as ClimbingSession, ActivityType
from app.models.ascent import Ascent, AscentStatus
from app.models.friendship import Friendship, FriendshipStatus
from app.models.session_exercise import SessionExercise
from app.schemas.session import SessionCreate, SessionResponse, SessionUpdate, SessionWithAscents
from app.schemas.ascent import AscentCreate, AscentResponse
from app.schemas.session_exercise import SessionExerciseCreate, SessionExerciseResponse, SessionExerciseUpdate
from app.models.sense_rep import SenseRep
from app.schemas.sense_rep import SenseRepCreate, SenseRepResponse
from app.services.ascent_scope import normalize_ascent_scope
from app.services.workout_access import normalize_exercise_workout
from app.services.achievements import safe_sync_user_achievements

router = APIRouter(prefix="/sessions", tags=["Sessions"])


def _validate_competition_tag(
    db: Session, competition_id: int, gym_id: int, session_date
):
    """Ensure a league tag points to an active competition of that gym/date.

    Returns the resolved Competition, so callers can use its week helpers.
    """
    from app.models.competition import Competition, CompetitionStatus

    competition = db.query(Competition).filter(Competition.id == competition_id).first()
    if not competition:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Competition not found",
        )
    if competition.gym_id != gym_id:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Competition does not belong to the session's gym",
        )
    if competition.status != CompetitionStatus.ACTIVE:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Competition is not active",
        )
    if not competition.contains(session_date):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Session date is outside the competition window",
        )
    if competition.is_rest_week(competition.week_index(session_date)):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="That week is a rest week in the competition",
        )
    return competition


def is_friend(db: Session, user_id: int, other_user_id: int) -> bool:
    """Check if two users are friends."""
    if user_id == other_user_id:
        return True
    friendship = db.query(Friendship).filter(
        or_(
            and_(Friendship.user_id == user_id, Friendship.friend_id == other_user_id),
            and_(Friendship.user_id == other_user_id, Friendship.friend_id == user_id)
        ),
        Friendship.status == FriendshipStatus.ACCEPTED
    ).first()
    return friendship is not None



def _naive_utc(value: Optional[datetime]) -> Optional[datetime]:
    """Normalise an incoming timestamp to naive UTC for SQLite storage."""
    if value is None:
        return None
    if value.tzinfo is not None:
        return value.astimezone(timezone.utc).replace(tzinfo=None)
    return value


def _owned_session(db: Session, session_id: int, current_user: User) -> ClimbingSession:
    session = db.query(ClimbingSession).filter(
        ClimbingSession.id == session_id,
        ClimbingSession.user_id == current_user.id,
    ).first()
    if not session:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Session not found",
        )
    return session


def _discipline_breakdown_from_grades(ascents, grades: dict[int, Grade]) -> dict:
    """Count ascents by discipline and find the hardest sent grade of each."""
    breakdown = {
        "boulder_ascents": 0,
        "rope_ascents": 0,
        "board_ascents": 0,
        "max_boulder_grade": None,
        "max_rope_grade": None,
        "max_board_grade": None,
    }
    if not ascents:
        return breakdown

    best = {Discipline.BOULDER: None, Discipline.ROPE: None, Discipline.BOARD: None}
    best_difficulty = {Discipline.BOULDER: 0.0, Discipline.ROPE: 0.0, Discipline.BOARD: 0.0}

    for ascent in ascents:
        grade = grades.get(ascent.grade_id)
        if grade is None:
            continue
        discipline = grade.discipline or Discipline.BOULDER
        if discipline == Discipline.ROPE:
            breakdown["rope_ascents"] += 1
        elif discipline == Discipline.BOARD:
            breakdown["board_ascents"] += 1
        else:
            breakdown["boulder_ascents"] += 1

        if ascent.status in (AscentStatus.PROJECT, AscentStatus.ATTEMPT):
            continue
        difficulty = grade.relative_difficulty or 0
        if best[discipline] is None or difficulty > best_difficulty[discipline]:
            best[discipline] = grade.label
            best_difficulty[discipline] = difficulty

    breakdown["max_boulder_grade"] = best[Discipline.BOULDER]
    breakdown["max_rope_grade"] = best[Discipline.ROPE]
    breakdown["max_board_grade"] = best[Discipline.BOARD]
    return breakdown


def _discipline_breakdown(ascents, db: Session) -> dict:
    """Count ascents by discipline and find the hardest sent grade of each."""
    if not ascents:
        return _discipline_breakdown_from_grades(ascents, {})
    grade_ids = {a.grade_id for a in ascents}
    grades = {
        g.id: g
        for g in db.query(Grade).filter(Grade.id.in_(grade_ids)).all()
    }
    return _discipline_breakdown_from_grades(ascents, grades)


def enrich_sessions(sessions: List[ClimbingSession], db: Session) -> List[dict]:
    """Batch-enrich sessions with computed fields in constant SQL queries (3 queries max)."""
    if not sessions:
        return []

    session_ids = [s.id for s in sessions]
    gym_ids = {s.gym_id for s in sessions if s.gym_id}
    gyms_by_id = (
        {g.id: g for g in db.query(Gym).filter(Gym.id.in_(gym_ids)).all()}
        if gym_ids
        else {}
    )

    all_ascents = db.query(Ascent).filter(Ascent.session_id.in_(session_ids)).all()
    ascents_by_session: dict[int, list[Ascent]] = {}
    grade_ids = set()
    for a in all_ascents:
        ascents_by_session.setdefault(a.session_id, []).append(a)
        grade_ids.add(a.grade_id)

    grades_by_id = (
        {g.id: g for g in db.query(Grade).filter(Grade.id.in_(grade_ids)).all()}
        if grade_ids
        else {}
    )

    enriched = []
    for session in sessions:
        gym = gyms_by_id.get(session.gym_id) if session.gym_id else None
        gym_name = gym.name if gym else "Entrenamiento en casa"
        gym_location = gym.location if gym else None
        activity_type = session.activity_type or ActivityType.GYM

        ascents = ascents_by_session.get(session.id, [])
        total_ascents = len(ascents)
        flashes = sum(1 for a in ascents if a.status == AscentStatus.FLASH)
        sends = sum(
            1 for a in ascents if a.status in (AscentStatus.SEND, AscentStatus.FLASH)
        )
        breakdown = _discipline_breakdown_from_grades(ascents, grades_by_id)

        enriched.append({
            "id": session.id,
            "user_id": session.user_id,
            "gym_id": session.gym_id,
            "activity_type": activity_type,
            "date": session.date,
            "title": session.title,
            "subtitle": session.subtitle,
            "notes": session.notes,
            "started_at": session.started_at,
            "ended_at": session.ended_at,
            "created_at": session.created_at,
            "updated_at": session.updated_at,
            "strava_activity_id": session.strava_activity_id,
            "gym_name": gym_name,
            "gym_location": gym_location,
            "total_ascents": total_ascents,
            "flashes": flashes,
            "sends": sends,
            "max_grade_label": breakdown["max_boulder_grade"],
            **breakdown,
        })
    return enriched


def enrich_session(session: ClimbingSession, db: Session) -> dict:
    """Add computed fields to a single session."""
    return enrich_sessions([session], db)[0]


@router.get("", response_model=List[SessionResponse])
def list_sessions(
    skip: int = Query(0, ge=0),
    limit: int = Query(50, ge=1, le=100),
    gym_id: Optional[int] = None,
    activity_type: Optional[ActivityType] = None,
    date_from: Optional[date] = None,
    date_to: Optional[date] = None,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    List current user's sessions with optional filters.
    """
    query = db.query(ClimbingSession).filter(
        ClimbingSession.user_id == current_user.id
    )
    
    if gym_id:
        query = query.filter(ClimbingSession.gym_id == gym_id)
    
    if activity_type:
        query = query.filter(ClimbingSession.activity_type == activity_type)
    
    if date_from:
        query = query.filter(ClimbingSession.date >= date_from)
    
    if date_to:
        query = query.filter(ClimbingSession.date <= date_to)
    
    sessions = query.order_by(ClimbingSession.date.desc()).offset(skip).limit(limit).all()
    
    # Enrich all sessions in constant batched SQL queries
    return enrich_sessions(sessions, db)


@router.post("", response_model=SessionResponse, status_code=status.HTTP_201_CREATED)
def create_session(
    session_data: SessionCreate,
    response: Response,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Create a new session.

    - ``activity_type=gym``: requires ``gym_id`` (climbing at a gym).
    - ``activity_type=home``: ``gym_id`` is ignored/cleared (training at home).
    - ``client_uuid`` makes the create idempotent for offline-first clients.
    """
    data = session_data.model_dump()
    client_uuid = data.pop("client_uuid", None)
    started_at = _naive_utc(data.pop("started_at", None))
    ended_at = _naive_utc(data.pop("ended_at", None))

    if started_at and ended_at and ended_at < started_at:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="ended_at cannot be before started_at",
        )

    if client_uuid:
        existing = db.query(ClimbingSession).filter(
            ClimbingSession.user_id == current_user.id,
            ClimbingSession.client_uuid == client_uuid,
        ).first()
        if existing:
            response.status_code = status.HTTP_200_OK
            return enrich_session(existing, db)

    data["client_uuid"] = client_uuid
    data["started_at"] = started_at or datetime.utcnow()
    if ended_at is not None:
        data["ended_at"] = ended_at

    if session_data.activity_type == ActivityType.GYM:
        if not session_data.gym_id:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="gym_id is required for gym activities"
            )
        gym = db.query(Gym).filter(Gym.id == session_data.gym_id).first()
        if not gym:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail="Gym not found"
            )
    else:
        # Home activities are not tied to a gym.
        data["gym_id"] = None

    session = ClimbingSession(
        user_id=current_user.id,
        **data
    )
    
    db.add(session)
    db.commit()
    db.refresh(session)
    safe_sync_user_achievements(db, current_user.id, scope="session")
    
    return enrich_session(session, db)


@router.get("/{session_id}", response_model=SessionWithAscents)
def get_session(
    session_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Get a specific session with all its ascents.
    Users can view their own sessions or sessions from friends.
    """
    session = db.query(ClimbingSession).filter(
        ClimbingSession.id == session_id
    ).first()
    
    if not session:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Session not found"
        )
    
    # Check if user can view this session (own session or friend's session)
    if session.user_id != current_user.id:
        if not is_friend(db, current_user.id, session.user_id):
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail="You can only view your own sessions or your friends' sessions"
            )
    
    # Get gym name
    gym = db.query(Gym).filter(Gym.id == session.gym_id).first() if session.gym_id else None
    gym_name = gym.name if gym else "Entrenamiento en casa"
    activity_type = session.activity_type or ActivityType.GYM
    
    # Get session owner username
    session_owner = db.query(User).filter(User.id == session.user_id).first()
    owner_username = session_owner.username if session_owner else "Usuario"
    
    # Calculate summary stats
    ascents = session.ascents
    exercises = session.exercises
    breakdown = _discipline_breakdown(ascents, db)
    
    return {
        "id": session.id,
        "user_id": session.user_id,
        "gym_id": session.gym_id,
        "activity_type": activity_type,
        "date": session.date,
        "title": session.title,
        "subtitle": session.subtitle,
        "notes": session.notes,
        "started_at": session.started_at,
        "ended_at": session.ended_at,
        "created_at": session.created_at,
        "updated_at": session.updated_at,
        "strava_activity_id": session.strava_activity_id,
        "gym_name": gym_name,
        "ascents": ascents,
        "exercises": exercises,
        "total_ascents": len(ascents),
        "sends": len([a for a in ascents if a.status in [AscentStatus.SEND, AscentStatus.REPEAT]]),
        "flashes": len([a for a in ascents if a.status == AscentStatus.FLASH]),
        "projects": len([a for a in ascents if a.status == AscentStatus.PROJECT]),
        "owner_username": owner_username,
        "is_own": session.user_id == current_user.id,
        "max_grade_label": breakdown["max_boulder_grade"],
        **breakdown,
    }


@router.patch("/{session_id}", response_model=SessionResponse)
def update_session(
    session_id: int,
    session_data: SessionUpdate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Update a session (e.g., add notes or end time).
    """
    session = db.query(ClimbingSession).filter(
        ClimbingSession.id == session_id,
        ClimbingSession.user_id == current_user.id
    ).first()
    
    if not session:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Session not found"
        )
    
    update_data = session_data.model_dump(exclude_unset=True)
    if "started_at" in update_data:
        update_data["started_at"] = _naive_utc(update_data["started_at"])
    if "ended_at" in update_data:
        update_data["ended_at"] = _naive_utc(update_data["ended_at"])

    effective_start = update_data.get("started_at", session.started_at)
    effective_end = update_data.get("ended_at", session.ended_at)
    if effective_start and effective_end and effective_end < effective_start:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="ended_at cannot be before started_at",
        )

    target_type = update_data.get("activity_type", session.activity_type) or ActivityType.GYM
    target_gym_id = update_data.get("gym_id", session.gym_id)

    if target_type == ActivityType.GYM:
        if not target_gym_id:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="gym_id is required for gym activities"
            )
        gym = db.query(Gym).filter(Gym.id == target_gym_id).first()
        if not gym:
            raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Gym not found")
    else:
        # Switching to a home activity: only allowed if it has no ascents.
        if session.ascents:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Cannot convert a session with ascents into a home activity"
            )
        update_data["gym_id"] = None

    for field, value in update_data.items():
        setattr(session, field, value)
    
    db.commit()
    db.refresh(session)
    
    return enrich_session(session, db)


@router.post("/{session_id}/end", response_model=SessionResponse)
def end_session(
    session_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    End a climbing session (set ended_at to now).
    """
    session = db.query(ClimbingSession).filter(
        ClimbingSession.id == session_id,
        ClimbingSession.user_id == current_user.id
    ).first()
    
    if not session:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Session not found"
        )
    
    session.ended_at = datetime.utcnow()
    db.commit()
    db.refresh(session)
    
    return enrich_session(session, db)


@router.post("/{session_id}/reopen", response_model=SessionResponse)
def reopen_session(
    session_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Reopen a finished climbing session (clear ended_at).
    Useful for editing ascents after accidentally ending a session.
    """
    session = db.query(ClimbingSession).filter(
        ClimbingSession.id == session_id,
        ClimbingSession.user_id == current_user.id
    ).first()
    
    if not session:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Session not found"
        )
    
    session.ended_at = None
    db.commit()
    db.refresh(session)
    
    return enrich_session(session, db)


@router.delete("/{session_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_session(
    session_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Delete a session and all its ascents.
    """
    session = db.query(ClimbingSession).filter(
        ClimbingSession.id == session_id,
        ClimbingSession.user_id == current_user.id
    ).first()
    
    if not session:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Session not found"
        )
    
    db.delete(session)
    db.commit()


# Ascents within a session
@router.post("/{session_id}/ascents", response_model=AscentResponse, status_code=status.HTTP_201_CREATED)
def add_ascent(
    session_id: int,
    ascent_data: AscentCreate,
    response: Response,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Add an ascent to a session.
    This is the main action - logging a boulder you climbed!
    """
    session = db.query(ClimbingSession).filter(
        ClimbingSession.id == session_id,
        ClimbingSession.user_id == current_user.id
    ).first()
    
    if not session:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Session not found"
        )
    
    if ascent_data.client_uuid:
        existing = db.query(Ascent).filter(
            Ascent.session_id == session_id,
            Ascent.client_uuid == ascent_data.client_uuid,
        ).first()
        if existing:
            response.status_code = status.HTTP_200_OK
            return existing

    # Ascents need a gym (grades are gym-scoped). Home activities can't have them.
    if session.gym_id is None:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Cannot log ascents in an activity without a gym. Use exercises instead."
        )
    
    # Verify grade exists and belongs to the session's gym
    from app.models.grade import Grade
    grade = db.query(Grade).filter(Grade.id == ascent_data.grade_id).first()
    
    if not grade:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Grade not found"
        )
    
    if grade.gym_id != session.gym_id:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Grade does not belong to the session's gym"
        )

    if not grade.is_active:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Este grado está archivado y no admite bloques nuevos"
        )

    # League tagging: the competition must run at this gym and cover the date.
    if ascent_data.competition_id is not None:
        if ascent_data.competition_block is None:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="competition_block is required for league ascents",
            )
        _validate_competition_tag(
            db, ascent_data.competition_id, session.gym_id, session.date
        )

    data = ascent_data.model_dump()
    scope = normalize_ascent_scope(
        grade,
        board_type=data.get("board_type"),
        climb_name=data.get("climb_name"),
        angle=data.get("angle"),
        competition_id=data.get("competition_id"),
    )
    data.update(scope)

    ascent = Ascent(
        session_id=session_id,
        **data
    )
    
    db.add(ascent)
    db.commit()
    db.refresh(ascent)
    safe_sync_user_achievements(db, current_user.id, scope="ascent")
    
    return ascent


@router.get("/{session_id}/ascents", response_model=List[AscentResponse])
def list_session_ascents(
    session_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    List all ascents in a session.
    Users can view their own sessions or sessions from friends.
    """
    session = db.query(ClimbingSession).filter(
        ClimbingSession.id == session_id
    ).first()
    
    if not session:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Session not found"
        )
    
    # Check if user can view this session (own session or friend's session)
    if session.user_id != current_user.id:
        if not is_friend(db, current_user.id, session.user_id):
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail="You can only view your own sessions or your friends' sessions"
            )
    
    return session.ascents


# ===== Session Exercises Endpoints =====

@router.post("/{session_id}/exercises", response_model=SessionExerciseResponse, status_code=status.HTTP_201_CREATED)
def add_exercise_to_session(
    session_id: int,
    exercise: SessionExerciseCreate,
    response: Response,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Add a complementary exercise (pullups, campus, etc.) to a session.
    """
    # Verify session exists and belongs to user
    session = db.query(ClimbingSession).filter(ClimbingSession.id == session_id).first()
    
    if not session:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Session not found"
        )
    
    if session.user_id != current_user.id:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="You can only add exercises to your own sessions"
        )

    if exercise.client_uuid:
        existing = db.query(SessionExercise).filter(
            SessionExercise.session_id == session_id,
            SessionExercise.client_uuid == exercise.client_uuid,
        ).first()
        if existing:
            response.status_code = status.HTTP_200_OK
            return existing

    # Create exercise
    data = exercise.model_dump()
    normalize_exercise_workout(db, current_user, data)
    db_exercise = SessionExercise(
        session_id=session_id,
        **data
    )
    
    db.add(db_exercise)
    db.commit()
    db.refresh(db_exercise)
    safe_sync_user_achievements(db, current_user.id, scope="exercise")
    
    return db_exercise


@router.get("/{session_id}/exercises", response_model=List[SessionExerciseResponse])
def get_session_exercises(
    session_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Get all exercises for a session.
    """
    # Verify session exists
    session = db.query(ClimbingSession).filter(ClimbingSession.id == session_id).first()
    
    if not session:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Session not found"
        )
    
    # Check if user can view this session (own session or friend's session)
    if session.user_id != current_user.id:
        if not is_friend(db, current_user.id, session.user_id):
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail="You can only view your own sessions or your friends' sessions"
            )
    
    return session.exercises


@router.put("/exercises/{exercise_id}", response_model=SessionExerciseResponse)
def update_exercise(
    exercise_id: int,
    exercise_update: SessionExerciseUpdate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Update an exercise.
    """
    db_exercise = db.query(SessionExercise).filter(SessionExercise.id == exercise_id).first()
    
    if not db_exercise:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Exercise not found"
        )
    
    # Verify ownership through session
    session = db.query(ClimbingSession).filter(ClimbingSession.id == db_exercise.session_id).first()
    if not session or session.user_id != current_user.id:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="You can only update your own exercises"
        )
    
    # Update fields
    update_data = exercise_update.model_dump(exclude_unset=True)
    if any(
        key in update_data
        for key in ("workout_id", "workout_block_id", "workout_name")
    ):
        merged = {
            "workout_id": update_data.get("workout_id", db_exercise.workout_id),
            "workout_block_id": update_data.get(
                "workout_block_id", db_exercise.workout_block_id
            ),
            "workout_name": update_data.get(
                "workout_name", db_exercise.workout_name
            ),
        }
        normalize_exercise_workout(db, current_user, merged)
        update_data.update(
            {
                "workout_id": merged.get("workout_id"),
                "workout_block_id": merged.get("workout_block_id"),
                "workout_name": merged.get("workout_name"),
            }
        )

    for field, value in update_data.items():
        setattr(db_exercise, field, value)
    
    db.commit()
    db.refresh(db_exercise)
    
    return db_exercise


@router.delete("/exercises/{exercise_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_exercise(
    exercise_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Delete an exercise.
    """
    db_exercise = db.query(SessionExercise).filter(SessionExercise.id == exercise_id).first()
    
    if not db_exercise:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Exercise not found"
        )
    
    # Verify ownership through session
    session = db.query(ClimbingSession).filter(ClimbingSession.id == db_exercise.session_id).first()
    if not session or session.user_id != current_user.id:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="You can only delete your own exercises"
        )
    
    db.delete(db_exercise)
    db.commit()
    
    return None


# ===== Chalkin Sense reps (force measurements per exercise) =====

def _get_owned_exercise(db: Session, exercise_id: int, current_user: User) -> SessionExercise:
    """Fetch an exercise verifying it belongs to the current user's session."""
    exercise = db.query(SessionExercise).filter(SessionExercise.id == exercise_id).first()
    if not exercise:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Exercise not found"
        )
    session = db.query(ClimbingSession).filter(ClimbingSession.id == exercise.session_id).first()
    if not session or session.user_id != current_user.id:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="You can only manage your own exercises"
        )
    return exercise


@router.post(
    "/exercises/{exercise_id}/reps",
    response_model=List[SenseRepResponse],
    status_code=status.HTTP_201_CREATED,
)
def add_sense_reps(
    exercise_id: int,
    reps: List[SenseRepCreate],
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Save one or more force reps measured with Chalkin Sense for an exercise.

    The client records a set of reps and posts them in bulk.
    """
    exercise = _get_owned_exercise(db, exercise_id, current_user)

    created = []
    for index, rep in enumerate(reps, start=1):
        if rep.client_uuid:
            existing = db.query(SenseRep).filter(
                SenseRep.exercise_id == exercise.id,
                SenseRep.client_uuid == rep.client_uuid,
            ).first()
            if existing:
                created.append(existing)
                continue

        data = rep.model_dump()
        # Defaults for optional fields
        data.setdefault("source", "sense")
        if data.get("rep_index") is None:
            data["rep_index"] = index
        if data.get("measured_at") is not None:
            data["measured_at"] = _naive_utc(data["measured_at"])
        db_rep = SenseRep(
            exercise_id=exercise.id,
            session_id=exercise.session_id,
            **data,
        )
        db.add(db_rep)
        created.append(db_rep)

    db.commit()
    for rep in created:
        db.refresh(rep)
    if created:
        safe_sync_user_achievements(db, current_user.id, scope="sense")

    return created


@router.get("/exercises/{exercise_id}/reps", response_model=List[SenseRepResponse])
def list_sense_reps(
    exercise_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    List the force reps of an exercise. Owners and friends can view them.
    """
    exercise = db.query(SessionExercise).filter(SessionExercise.id == exercise_id).first()
    if not exercise:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Exercise not found"
        )
    session = db.query(ClimbingSession).filter(ClimbingSession.id == exercise.session_id).first()
    if not session:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Session not found"
        )
    if session.user_id != current_user.id:
        if not is_friend(db, current_user.id, session.user_id):
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail="You can only view your own sessions or your friends' sessions"
            )
    return (
        db.query(SenseRep)
        .filter(SenseRep.exercise_id == exercise_id)
        .order_by(SenseRep.set_index, SenseRep.rep_index)
        .all()
    )


@router.delete("/reps/{rep_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_sense_rep(
    rep_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """Delete a single force rep."""
    rep = db.query(SenseRep).filter(SenseRep.id == rep_id).first()
    if not rep:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Rep not found"
        )
    _get_owned_exercise(db, rep.exercise_id, current_user)
    db.delete(rep)
    db.commit()
    return None
