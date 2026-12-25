"""Shared social/friendship query helpers."""
from typing import List

from sqlalchemy import and_, or_
from sqlalchemy.orm import Session

from app.models.friendship import Friendship, FriendshipStatus


def are_friends(db: Session, user_a_id: int, user_b_id: int) -> bool:
    """Return True if the two users are the same user or accepted friends."""
    if user_a_id == user_b_id:
        return True
    friendship = (
        db.query(Friendship.id)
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


def accepted_friend_ids(db: Session, user_id: int) -> List[int]:
    """Return the deduplicated list of accepted friend user IDs for ``user_id``."""
    rows = (
        db.query(Friendship.user_id, Friendship.friend_id)
        .filter(
            or_(
                Friendship.user_id == user_id,
                Friendship.friend_id == user_id,
            ),
            Friendship.status == FriendshipStatus.ACCEPTED,
        )
        .all()
    )
    seen: list[int] = []
    seen_set: set[int] = set()
    for uid, fid in rows:
        other = fid if uid == user_id else uid
        if other not in seen_set:
            seen_set.add(other)
            seen.append(other)
    return seen
