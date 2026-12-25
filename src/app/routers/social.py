"""
Social router - friends, search, and activity feed.
"""
from typing import List, Optional
from fastapi import APIRouter, Depends, HTTPException, status, Query
from sqlalchemy.orm import Session
from sqlalchemy import or_, and_, desc, func

from app.db.base import get_db
from app.core.deps import get_current_user
from app.models.user import User
from app.models.friendship import Friendship, FriendshipStatus
from app.services.push import send_push_notification
from app.services.achievements import safe_sync_user_achievements
from app.models.session import Session as ClimbingSession
from app.models.ascent import Ascent, AscentStatus
from app.models.board import Discipline
from app.models.grade import Grade
from app.models.gym import Gym
from app.schemas.social import (
    UserSearchResult, 
    FriendshipCreate, 
    FriendshipResponse,
    FriendResponse,
    FeedItem,
    FeedResponse,
    UserProfileResponse,
    SuggestionsResponse
)

router = APIRouter(prefix="/social", tags=["Social"])


@router.get("/search/suggestions", response_model=SuggestionsResponse)
def search_suggestions(
    skip: int = Query(0, ge=0),
    limit: int = Query(10, ge=1, le=20),
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Get user suggestions (most recent users excluding self).
    Used when the search input is focused but empty.
    """
    users = db.query(User).filter(
        User.id != current_user.id
    ).order_by(desc(User.created_at)).offset(skip).limit(limit + 1).all()
    
    has_more = len(users) > limit
    users = users[:limit]
    
    results = []
    for user in users:
        friendship = db.query(Friendship).filter(
            or_(
                and_(Friendship.user_id == current_user.id, Friendship.friend_id == user.id),
                and_(Friendship.user_id == user.id, Friendship.friend_id == current_user.id)
            )
        ).first()
        
        friendship_status = None
        if friendship:
            if friendship.status == FriendshipStatus.ACCEPTED:
                friendship_status = "accepted"
            elif friendship.status == FriendshipStatus.PENDING:
                if friendship.user_id == current_user.id:
                    friendship_status = "pending"
                else:
                    friendship_status = "pending_received"
        
        results.append(UserSearchResult(
            id=user.id,
            username=user.username,
            profile_picture=user.profile_picture,
            friendship_status=friendship_status
        ))
    
    return SuggestionsResponse(users=results, has_more=has_more)


@router.get("/search", response_model=List[UserSearchResult])
def search_users(
    q: str = Query(..., min_length=1, description="Search query"),
    limit: int = Query(20, ge=1, le=50),
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Search for users by username.
    Returns users matching the query with their friendship status.
    """
    # Search users (case insensitive)
    users = db.query(User).filter(
        User.username.ilike(f"%{q}%"),
        User.id != current_user.id
    ).limit(limit).all()
    
    results = []
    for user in users:
        # Check friendship status
        friendship = db.query(Friendship).filter(
            or_(
                and_(Friendship.user_id == current_user.id, Friendship.friend_id == user.id),
                and_(Friendship.user_id == user.id, Friendship.friend_id == current_user.id)
            )
        ).first()
        
        friendship_status = None
        if friendship:
            if friendship.status == FriendshipStatus.ACCEPTED:
                friendship_status = "accepted"
            elif friendship.status == FriendshipStatus.PENDING:
                if friendship.user_id == current_user.id:
                    friendship_status = "pending"  # I sent the request
                else:
                    friendship_status = "pending_received"  # They sent me a request
        
        results.append(UserSearchResult(
            id=user.id,
            username=user.username,
            profile_picture=user.profile_picture,
            friendship_status=friendship_status
        ))
    
    return results


@router.post("/friends", response_model=FriendshipResponse, status_code=status.HTTP_201_CREATED)
def send_friend_request(
    request: FriendshipCreate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Send a friend request to another user.
    """
    if request.friend_id == current_user.id:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Cannot send friend request to yourself"
        )
    
    # Check if user exists
    friend = db.query(User).filter(User.id == request.friend_id).first()
    if not friend:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="User not found"
        )
    
    # Check if friendship already exists (in either direction)
    existing = db.query(Friendship).filter(
        or_(
            and_(Friendship.user_id == current_user.id, Friendship.friend_id == request.friend_id),
            and_(Friendship.user_id == request.friend_id, Friendship.friend_id == current_user.id)
        )
    ).first()
    
    if existing:
        if existing.status == FriendshipStatus.ACCEPTED:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Already friends"
            )
        elif existing.status == FriendshipStatus.PENDING:
            # If they sent us a request, accept it instead
            if existing.user_id == request.friend_id:
                existing.status = FriendshipStatus.ACCEPTED
                db.commit()
                db.refresh(existing)
                safe_sync_user_achievements(db, current_user.id, scope="social")
                safe_sync_user_achievements(db, existing.user_id, scope="social")

                # Notify sender that request was accepted
                send_push_notification(
                    db=db,
                    user_id=existing.user_id,
                    title="Solicitud aceptada",
                    body=f"{current_user.username} aceptó tu solicitud",
                    url="/friends"
                )

                return FriendshipResponse(
                    id=existing.id,
                    user_id=existing.user_id,
                    friend_id=existing.friend_id,
                    status=existing.status.value,
                    created_at=existing.created_at,
                    user_username=friend.username,
                    friend_username=current_user.username
                )
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Friend request already pending"
            )
    
    # Create new friend request
    friendship = Friendship(
        user_id=current_user.id,
        friend_id=request.friend_id,
        status=FriendshipStatus.PENDING
    )
    db.add(friendship)
    db.commit()
    db.refresh(friendship)

    # Notify the recipient about the new request
    send_push_notification(
        db=db,
        user_id=friend.id,
        title="Nueva solicitud de amistad",
        body=f"{current_user.username} quiere ser tu amigo",
        url="/friends"
    )
    
    return FriendshipResponse(
        id=friendship.id,
        user_id=friendship.user_id,
        friend_id=friendship.friend_id,
        status=friendship.status.value,
        created_at=friendship.created_at,
        user_username=current_user.username,
        friend_username=friend.username
    )


@router.get("/friends", response_model=List[FriendResponse])
def list_friends(
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    List all accepted friends.
    """
    friendships = db.query(Friendship).filter(
        or_(
            Friendship.user_id == current_user.id,
            Friendship.friend_id == current_user.id
        ),
        Friendship.status == FriendshipStatus.ACCEPTED
    ).all()
    
    friends = []
    for f in friendships:
        if f.user_id == current_user.id:
            friend_user = db.query(User).filter(User.id == f.friend_id).first()
        else:
            friend_user = db.query(User).filter(User.id == f.user_id).first()
        
        if friend_user:
            friends.append(FriendResponse(
                id=friend_user.id,
                username=friend_user.username,
                profile_picture=friend_user.profile_picture,
                friendship_id=f.id,
                since=f.updated_at
            ))
    
    return friends


@router.get("/friends/requests", response_model=List[FriendshipResponse])
def list_friend_requests(
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    List pending friend requests received.
    """
    requests = db.query(Friendship).filter(
        Friendship.friend_id == current_user.id,
        Friendship.status == FriendshipStatus.PENDING
    ).all()
    
    results = []
    for r in requests:
        sender = db.query(User).filter(User.id == r.user_id).first()
        results.append(FriendshipResponse(
            id=r.id,
            user_id=r.user_id,
            friend_id=r.friend_id,
            status=r.status.value,
            created_at=r.created_at,
            user_username=sender.username if sender else None,
            user_profile_picture=sender.profile_picture if sender else None,
            friend_username=current_user.username
        ))
    
    return results


@router.post("/friends/requests/{request_id}/accept", response_model=FriendshipResponse)
def accept_friend_request(
    request_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Accept a friend request.
    """
    friendship = db.query(Friendship).filter(
        Friendship.id == request_id,
        Friendship.friend_id == current_user.id,
        Friendship.status == FriendshipStatus.PENDING
    ).first()
    
    if not friendship:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Friend request not found"
        )
    
    friendship.status = FriendshipStatus.ACCEPTED
    db.commit()
    db.refresh(friendship)
    safe_sync_user_achievements(db, current_user.id, scope="social")
    safe_sync_user_achievements(db, friendship.user_id, scope="social")
    
    sender = db.query(User).filter(User.id == friendship.user_id).first()

    # Notify sender that request was accepted
    if sender:
        send_push_notification(
            db=db,
            user_id=sender.id,
            title="Solicitud aceptada",
            body=f"{current_user.username} aceptó tu solicitud",
            url="/friends"
        )
    
    return FriendshipResponse(
        id=friendship.id,
        user_id=friendship.user_id,
        friend_id=friendship.friend_id,
        status=friendship.status.value,
        created_at=friendship.created_at,
        user_username=sender.username if sender else None,
        friend_username=current_user.username
    )


@router.post("/friends/requests/{request_id}/reject", status_code=status.HTTP_204_NO_CONTENT)
def reject_friend_request(
    request_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Reject a friend request.
    """
    friendship = db.query(Friendship).filter(
        Friendship.id == request_id,
        Friendship.friend_id == current_user.id,
        Friendship.status == FriendshipStatus.PENDING
    ).first()
    
    if not friendship:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Friend request not found"
        )
    
    db.delete(friendship)
    db.commit()


@router.delete("/friends/{friend_id}", status_code=status.HTTP_204_NO_CONTENT)
def remove_friend(
    friend_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Remove a friend.
    """
    friendship = db.query(Friendship).filter(
        or_(
            and_(Friendship.user_id == current_user.id, Friendship.friend_id == friend_id),
            and_(Friendship.user_id == friend_id, Friendship.friend_id == current_user.id)
        ),
        Friendship.status == FriendshipStatus.ACCEPTED
    ).first()
    
    if not friendship:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Friendship not found"
        )
    
    db.delete(friendship)
    db.commit()


@router.get("/feed", response_model=FeedResponse)
def get_activity_feed(
    skip: int = Query(0, ge=0),
    limit: int = Query(20, ge=1, le=50),
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Get activity feed with own sessions and friends' sessions.
    Ordered by date, most recent first.
    """
    # Get list of friend IDs
    friendships = db.query(Friendship).filter(
        or_(
            Friendship.user_id == current_user.id,
            Friendship.friend_id == current_user.id
        ),
        Friendship.status == FriendshipStatus.ACCEPTED
    ).all()
    
    friend_ids = set()
    for f in friendships:
        if f.user_id == current_user.id:
            friend_ids.add(f.friend_id)
        else:
            friend_ids.add(f.user_id)
    
    # Include current user
    user_ids = list(friend_ids) + [current_user.id]
    
    # Get sessions from all these users
    sessions = db.query(ClimbingSession).filter(
        ClimbingSession.user_id.in_(user_ids)
    ).order_by(desc(ClimbingSession.date), desc(ClimbingSession.started_at)).offset(skip).limit(limit + 1).all()
    
    has_more = len(sessions) > limit
    sessions = sessions[:limit]
    
    # Build feed items
    items = [
        _build_feed_item(
            db, session, db.query(User).filter(User.id == session.user_id).first(),
            session.user_id == current_user.id,
        )
        for session in sessions
    ]
    
    return FeedResponse(items=items, has_more=has_more)


@router.get("/users/{user_id}", response_model=UserProfileResponse)
def get_user_profile(
    user_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Get a user's public profile with their stats and recent sessions.
    """
    # Get user
    user = db.query(User).filter(User.id == user_id).first()
    if not user:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="User not found"
        )
    
    # Check friendship status
    friendship = db.query(Friendship).filter(
        or_(
            and_(Friendship.user_id == current_user.id, Friendship.friend_id == user_id),
            and_(Friendship.user_id == user_id, Friendship.friend_id == current_user.id)
        )
    ).first()
    
    friendship_status = None
    if friendship:
        if friendship.status == FriendshipStatus.ACCEPTED:
            friendship_status = "accepted"
        elif friendship.status == FriendshipStatus.PENDING:
            if friendship.user_id == current_user.id:
                friendship_status = "pending"  # I sent the request
            else:
                friendship_status = "pending_received"  # They sent me a request
    
    # Get user stats
    total_sessions = (
        db.query(func.count(ClimbingSession.id))
        .filter(ClimbingSession.user_id == user_id)
        .scalar()
        or 0
    )

    # Count unique boulder sends (SEND + FLASH, excluding REPEAT/PROJECT/ATTEMPT)
    total_sends = 0
    max_grade_label = None
    if total_sessions:
        total_sends = (
            db.query(func.count(Ascent.id))
            .join(ClimbingSession, Ascent.session_id == ClimbingSession.id)
            .join(Grade, Ascent.grade_id == Grade.id)
            .filter(
                ClimbingSession.user_id == user_id,
                Ascent.status.in_([AscentStatus.SEND, AscentStatus.FLASH]),
                Grade.discipline == Discipline.BOULDER,
            )
            .scalar()
            or 0
        )

        if total_sends:
            max_grade = (
                db.query(Grade.label)
                .join(Ascent, Ascent.grade_id == Grade.id)
                .join(ClimbingSession, Ascent.session_id == ClimbingSession.id)
                .filter(
                    ClimbingSession.user_id == user_id,
                    Ascent.status.in_([AscentStatus.SEND, AscentStatus.FLASH]),
                    Grade.discipline == Discipline.BOULDER,
                )
                .order_by(desc(Grade.relative_difficulty))
                .first()
            )
            if max_grade:
                max_grade_label = max_grade[0]
    
    # Only self and accepted friends may see recent session details
    can_view_sessions = (user_id == current_user.id) or (friendship_status == "accepted")
    recent_sessions = []
    if can_view_sessions:
        recent_sessions_data = db.query(ClimbingSession).filter(
            ClimbingSession.user_id == user_id
        ).order_by(desc(ClimbingSession.date), desc(ClimbingSession.started_at)).limit(10).all()

        recent_sessions = [
            _build_feed_item(db, session, user, user_id == current_user.id)
            for session in recent_sessions_data
        ]
    
    return UserProfileResponse(
        id=user.id,
        username=user.username,
        profile_picture=user.profile_picture,
        home_gym_id=user.home_gym_id,
        home_gym_name=user.home_gym.name if user.home_gym else None,
        friendship_status=friendship_status,
        created_at=user.created_at,
        total_sessions=total_sessions,
        total_sends=total_sends,
        max_grade_label=max_grade_label,
        recent_sessions=recent_sessions
    )


@router.get("/users/{user_id}/sessions", response_model=FeedResponse)
def get_user_sessions(
    user_id: int,
    skip: int = Query(0, ge=0),
    limit: int = Query(20, ge=1, le=100),
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    List all sessions of a user.

    Only the user themselves or an accepted friend can see them; for anyone
    else this behaves as if the user had no sessions (no data leak).
    """
    user = db.query(User).filter(User.id == user_id).first()
    if not user:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="User not found"
        )

    is_self = user_id == current_user.id
    if not is_self and not _are_friends(db, current_user.id, user_id):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Only friends can see this user's activities"
        )

    sessions = db.query(ClimbingSession).filter(
        ClimbingSession.user_id == user_id
    ).order_by(
        desc(ClimbingSession.date), desc(ClimbingSession.started_at)
    ).offset(skip).limit(limit + 1).all()

    has_more = len(sessions) > limit
    sessions = sessions[:limit]

    items = [_build_feed_item(db, session, user, is_self) for session in sessions]

    return FeedResponse(items=items, has_more=has_more)


def _are_friends(db: Session, user_a_id: int, user_b_id: int) -> bool:
    """Return True if the two users are accepted friends."""
    friendship = db.query(Friendship).filter(
        or_(
            and_(Friendship.user_id == user_a_id, Friendship.friend_id == user_b_id),
            and_(Friendship.user_id == user_b_id, Friendship.friend_id == user_a_id)
        ),
        Friendship.status == FriendshipStatus.ACCEPTED
    ).first()
    return friendship is not None


def _feed_breakdown(db: Session, ascents) -> dict:
    """Count ascents by discipline and find each discipline's hardest send."""
    result = {
        "boulder_ascents": 0,
        "rope_ascents": 0,
        "board_ascents": 0,
        "max_boulder_grade": None,
        "max_rope_grade": None,
        "max_board_grade": None,
    }
    if not ascents:
        return result

    grade_ids = {a.grade_id for a in ascents}
    grades = {
        g.id: g
        for g in db.query(Grade).filter(Grade.id.in_(grade_ids)).all()
    }
    best = {Discipline.BOULDER: (None, None), Discipline.ROPE: (None, None), Discipline.BOARD: (None, None)}

    for ascent in ascents:
        grade = grades.get(ascent.grade_id)
        if not grade:
            continue
        discipline = grade.discipline or Discipline.BOULDER
        if discipline == Discipline.ROPE:
            result["rope_ascents"] += 1
        elif discipline == Discipline.BOARD:
            result["board_ascents"] += 1
        else:
            result["boulder_ascents"] += 1

        if ascent.status in (AscentStatus.PROJECT, AscentStatus.ATTEMPT):
            continue
        current_label, current_diff = best[discipline]
        if current_diff is None or grade.relative_difficulty > current_diff:
            best[discipline] = (grade.label, grade.relative_difficulty)

    result["max_boulder_grade"] = best[Discipline.BOULDER][0]
    result["max_rope_grade"] = best[Discipline.ROPE][0]
    result["max_board_grade"] = best[Discipline.BOARD][0]
    return result


def _build_feed_item(
    db: Session, session: ClimbingSession, user: User, is_own: bool
) -> FeedItem:
    """Build a FeedItem for a session, with its ascent/gym aggregates."""
    gym = db.query(Gym).filter(Gym.id == session.gym_id).first()
    ascents = db.query(Ascent).filter(Ascent.session_id == session.id).all()
    total_ascents = len(ascents)
    flashes = len([a for a in ascents if a.status == AscentStatus.FLASH])
    sends = len([a for a in ascents if a.status in [AscentStatus.SEND, AscentStatus.FLASH]])

    breakdown = _feed_breakdown(db, ascents)
    max_grade_label = breakdown["max_boulder_grade"]

    return FeedItem(
        session_id=session.id,
        user_id=session.user_id,
        username=user.username if user else "Usuario",
        profile_picture=user.profile_picture if user else None,
        activity_type=session.activity_type.value if session.activity_type else None,
        gym_id=session.gym_id,
        gym_name=gym.name if gym else "Entrenamiento en casa",
        gym_location=gym.location if gym else None,
        title=session.title,
        subtitle=session.subtitle,
        date=session.date,
        started_at=session.started_at or session.created_at,
        ended_at=session.ended_at,
        total_ascents=total_ascents,
        flashes=flashes,
        sends=sends,
        max_grade_label=max_grade_label,
        is_own=is_own,
        **breakdown,
    )
