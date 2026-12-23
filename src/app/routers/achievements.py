"""
Achievements router - read & evaluate user medals (self and accepted friends).
"""
from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy import and_, or_
from sqlalchemy.orm import Session

from app.core.deps import get_current_user
from app.db.base import get_db
from app.models.friendship import Friendship, FriendshipStatus
from app.models.user import User
from app.schemas.achievement import (
    MarkSeenRequest,
    UnseenAchievementsResponse,
    UserAchievementsResponse,
)
from app.services.achievements import (
    get_unseen_achievements,
    get_user_achievements,
    mark_achievements_seen,
)

router = APIRouter(prefix="/achievements", tags=["Achievements"])


def _are_friends(db: Session, user_a_id: int, user_b_id: int) -> bool:
    friendship = (
        db.query(Friendship)
        .filter(
            or_(
                and_(Friendship.user_id == user_a_id, Friendship.friend_id == user_b_id),
                and_(Friendship.user_id == user_b_id, Friendship.friend_id == user_a_id),
            ),
            Friendship.status == FriendshipStatus.ACCEPTED,
        )
        .first()
    )
    return friendship is not None


@router.get("/me", response_model=UserAchievementsResponse)
def get_my_achievements(
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    """Return the authenticated user's achievements, persisting any newly earned tiers."""
    return get_user_achievements(db, current_user)


@router.get("/unseen", response_model=UnseenAchievementsResponse)
def list_unseen_achievements(
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    """Return newly unlocked achievements not yet shown to the current user."""
    return get_unseen_achievements(db, current_user)


@router.post("/mark-seen", status_code=status.HTTP_204_NO_CONTENT)
def mark_my_achievements_seen(
    body: MarkSeenRequest = MarkSeenRequest(),
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    """Mark unseen achievements as seen for the authenticated user."""
    mark_achievements_seen(db, current_user.id, ids=body.ids)
    return None


@router.get("/users/{user_id}", response_model=UserAchievementsResponse)
def get_achievements_for_user(
    user_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    """
    Return a user's achievements.
    Visible only to the user themselves or their accepted friends.
    """
    user = db.query(User).filter(User.id == user_id).first()
    if not user:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="User not found",
        )

    if user_id != current_user.id and not _are_friends(db, current_user.id, user_id):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Only friends can view this user's achievements",
        )

    return get_user_achievements(db, user)
