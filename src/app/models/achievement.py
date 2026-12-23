"""
UserAchievement model - persisted record of unlocked achievement tiers per user.
"""
from datetime import datetime
from sqlalchemy import Column, Integer, String, DateTime, ForeignKey, UniqueConstraint
from sqlalchemy.orm import relationship

from app.db.base import Base


class UserAchievement(Base):
    """Stores each unlocked (achievement_key, tier) for a user with its unlock date."""

    __tablename__ = "user_achievements"

    id = Column(Integer, primary_key=True, index=True)
    user_id = Column(
        Integer,
        ForeignKey("users.id", ondelete="CASCADE"),
        nullable=False,
        index=True,
    )
    achievement_key = Column(String(64), nullable=False, index=True)
    # 1 for single-milestone achievements; 1..4 for tiered achievements.
    tier = Column(Integer, nullable=False, default=1)
    unlocked_at = Column(DateTime, nullable=False, default=datetime.utcnow)
    # NULL until the user dismisses/sees the unlock notification.
    seen_at = Column(DateTime, nullable=True, index=True)

    user = relationship("User")

    __table_args__ = (
        UniqueConstraint(
            "user_id",
            "achievement_key",
            "tier",
            name="uq_user_achievements_user_key_tier",
        ),
    )

    def __repr__(self) -> str:
        return (
            f"<UserAchievement user={self.user_id} "
            f"key={self.achievement_key} tier={self.tier}>"
        )
