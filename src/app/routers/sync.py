"""
Batch sync endpoint for the native Android app.

The client records sessions offline with client-generated UUIDs and sends them
in batches. Each session is processed independently: one invalid session does
not discard the rest of the batch.
"""
from datetime import datetime
from typing import Optional

from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy.orm import Session

from app.core.deps import get_current_user
from app.db.base import get_db
from app.models.ascent import Ascent
from app.models.grade import Grade
from app.models.gym import Gym
from app.models.session import Session as ClimbingSession, ActivityType
from app.models.session_exercise import SessionExercise
from app.models.sense_rep import SenseRep
from app.models.user import User
from app.routers.sessions import _naive_utc, _validate_competition_tag
from app.services.ascent_scope import normalize_ascent_scope
from app.schemas.sync import (
    SyncExercise,
    SyncRequest,
    SyncResponse,
    SyncSession,
    SyncSessionResult,
    SyncAscent,
)

router = APIRouter(prefix="/sync", tags=["Sync"])


def _session_for_item(
    db: Session, user: User, item: SyncSession
) -> Optional[ClimbingSession]:
    """Find the target session: explicit server id or client UUID."""
    if item.session_id is not None:
        session = db.query(ClimbingSession).filter(
            ClimbingSession.id == item.session_id,
            ClimbingSession.user_id == user.id,
        ).first()
        if not session:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail="Session not found",
            )
        return session

    return db.query(ClimbingSession).filter(
        ClimbingSession.user_id == user.id,
        ClimbingSession.client_uuid == item.client_uuid,
    ).first()


def _create_session(db: Session, user: User, item: SyncSession) -> ClimbingSession:
    started_at = _naive_utc(item.started_at) or datetime.utcnow()
    ended_at = _naive_utc(item.ended_at)
    if ended_at is not None and ended_at < started_at:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="ended_at cannot be before started_at",
        )

    gym_id = item.gym_id
    if item.activity_type == ActivityType.GYM:
        if not gym_id:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="gym_id is required for gym activities",
            )
        if not db.query(Gym).filter(Gym.id == gym_id).first():
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail="Gym not found",
            )
    else:
        gym_id = None

    session = ClimbingSession(
        user_id=user.id,
        gym_id=gym_id,
        activity_type=item.activity_type,
        date=item.date,
        title=item.title,
        subtitle=item.subtitle,
        notes=item.notes,
        client_uuid=item.client_uuid,
        started_at=started_at,
        ended_at=ended_at,
    )
    db.add(session)
    db.flush()
    return session


def _add_ascent(
    db: Session, session: ClimbingSession, item: SyncAscent
) -> bool:
    if session.gym_id is None:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Cannot log ascents in an activity without a gym",
        )

    grade = db.query(Grade).filter(Grade.id == item.grade_id).first()
    if not grade:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Grade not found",
        )
    if grade.gym_id != session.gym_id:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Grade does not belong to the session's gym",
        )
    if not grade.is_active:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="El grado está archivado y no admite bloques nuevos",
        )

    if item.competition_id is not None:
        if item.competition_block is None:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="competition_block is required for league ascents",
            )
        _validate_competition_tag(
            db, item.competition_id, session.gym_id, session.date
        )

    scope = normalize_ascent_scope(
        grade,
        board_type=item.board_type,
        climb_name=item.climb_name,
        angle=item.angle,
        competition_id=item.competition_id,
    )

    if item.client_uuid:
        existing = db.query(Ascent).filter(
            Ascent.session_id == session.id,
            Ascent.client_uuid == item.client_uuid,
        ).first()
        if existing:
            changed = (
                existing.grade_id != item.grade_id
                or existing.status != item.status
                or existing.attempts != item.attempts
                or existing.notes != item.notes
                or existing.photo_url != item.photo_url
                or existing.competition_id != item.competition_id
                or existing.competition_block != item.competition_block
                or existing.board_type != scope["board_type"]
                or existing.climb_name != scope["climb_name"]
                or existing.angle != scope["angle"]
            )
            if not changed:
                return False
            existing.grade_id = item.grade_id
            existing.status = item.status
            existing.attempts = item.attempts
            existing.notes = item.notes
            existing.photo_url = item.photo_url
            existing.competition_id = item.competition_id
            existing.competition_block = item.competition_block
            existing.board_type = scope["board_type"]
            existing.climb_name = scope["climb_name"]
            existing.angle = scope["angle"]
            return True

    ascent = Ascent(
        session_id=session.id,
        grade_id=item.grade_id,
        status=item.status,
        attempts=item.attempts,
        notes=item.notes,
        photo_url=item.photo_url,
        competition_id=item.competition_id,
        competition_block=item.competition_block,
        client_uuid=item.client_uuid,
        **scope,
    )
    db.add(ascent)
    return True


def _add_exercise(
    db: Session, session: ClimbingSession, item: SyncExercise
) -> bool:
    exercise = db.query(SessionExercise).filter(
        SessionExercise.session_id == session.id,
        SessionExercise.client_uuid == item.client_uuid,
    ).first()

    added = False
    if exercise is None:
        exercise = SessionExercise(
            session_id=session.id,
            exercise_type=item.exercise_type,
            sets=item.sets,
            reps=item.reps,
            weight=item.weight,
            notes=item.notes,
            protocol=item.protocol,
            edge_depth_mm=item.edge_depth_mm,
            hand=item.hand,
            grip=item.grip,
            added_weight_kg=item.added_weight_kg,
            body_weight_kg=item.body_weight_kg,
            client_uuid=item.client_uuid,
        )
        db.add(exercise)
        db.flush()
        added = True
    else:
        changed = (
            exercise.exercise_type != item.exercise_type
            or exercise.sets != item.sets
            or exercise.reps != item.reps
            or exercise.weight != item.weight
            or exercise.notes != item.notes
            or exercise.protocol != item.protocol
            or exercise.edge_depth_mm != item.edge_depth_mm
            or exercise.hand != item.hand
            or exercise.grip != item.grip
            or exercise.added_weight_kg != item.added_weight_kg
            or exercise.body_weight_kg != item.body_weight_kg
        )
        if changed:
            exercise.exercise_type = item.exercise_type
            exercise.sets = item.sets
            exercise.reps = item.reps
            exercise.weight = item.weight
            exercise.notes = item.notes
            exercise.protocol = item.protocol
            exercise.edge_depth_mm = item.edge_depth_mm
            exercise.hand = item.hand
            exercise.grip = item.grip
            exercise.added_weight_kg = item.added_weight_kg
            exercise.body_weight_kg = item.body_weight_kg
            added = True

    for rep in item.sense_reps:
        existing_rep = db.query(SenseRep).filter(
            SenseRep.exercise_id == exercise.id,
            SenseRep.client_uuid == rep.client_uuid,
        ).first()
        if existing_rep:
            continue
        db.add(
            SenseRep(
                exercise_id=exercise.id,
                session_id=session.id,
                set_index=rep.set_index,
                rep_index=rep.rep_index,
                peak_force_kg=rep.peak_force_kg,
                mean_force_kg=rep.mean_force_kg,
                rfd_kg_s=rep.rfd_kg_s,
                tut_s=rep.tut_s,
                duration_s=rep.duration_s,
                source=rep.source,
                calibration_zero=rep.calibration_zero,
                calibration_scale=rep.calibration_scale,
                measured_at=_naive_utc(rep.measured_at) or datetime.utcnow(),
                client_uuid=rep.client_uuid,
            )
        )
        added = True

    return added


@router.post("", response_model=SyncResponse)
def sync_sessions(
    payload: SyncRequest,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    """Create offline sessions and/or add children to existing ones."""
    results = []

    for item in payload.sessions:
        try:
            session = _session_for_item(db, current_user, item)
            created = session is None
            updated_session = False
            if created:
                session = _create_session(db, current_user, item)
            else:
                # The session was already synced (for example it was created
                # while active and ended later). Update the fields the client
                # is allowed to change when it sends them.
                ended_at = _naive_utc(item.ended_at)
                if ended_at is not None and session.ended_at != ended_at:
                    session.ended_at = ended_at
                    updated_session = True
                if item.title is not None and session.title != item.title:
                    session.title = item.title
                    updated_session = True
                if item.notes is not None and session.notes != item.notes:
                    session.notes = item.notes
                    updated_session = True

            added_children = False
            for ascent in item.ascents:
                if _add_ascent(db, session, ascent):
                    added_children = True
            for exercise in item.exercises:
                if _add_exercise(db, session, exercise):
                    added_children = True

            db.commit()
            db.refresh(session)
            if created:
                result_status = "created"
            elif added_children or updated_session:
                result_status = "updated"
            else:
                result_status = "existing"
            results.append(
                SyncSessionResult(
                    client_uuid=item.client_uuid,
                    session_id=session.id,
                    status=result_status,
                )
            )
        except HTTPException as exc:
            db.rollback()
            results.append(
                SyncSessionResult(
                    client_uuid=item.client_uuid,
                    status="error",
                    error=str(exc.detail),
                )
            )
        except Exception as exc:  # noqa: BLE001 - one bad session must not stop the batch
            db.rollback()
            results.append(
                SyncSessionResult(
                    client_uuid=item.client_uuid,
                    status="error",
                    error=str(exc),
                )
            )

    return SyncResponse(results=results, synced_at=datetime.utcnow())
