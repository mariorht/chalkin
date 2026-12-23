"""
Pydantic schemas for user achievements and medals.
"""
from datetime import datetime
from typing import List, Optional
from pydantic import BaseModel


class AchievementTierStatus(BaseModel):
    """Status of one tier within an achievement."""
    tier: int
    threshold: int
    pill: str
    unlocked: bool
    unlocked_at: Optional[datetime] = None


class AchievementItem(BaseModel):
    """Full status of a single achievement for a user."""
    key: str
    category: str
    title: str
    description: str
    icon: str
    kind: str  # "single" | "tiered"
    color: str
    unlocked_tier: int  # 0 = locked, 1..max_tier
    max_tier: int
    display_tier: str  # "locked" | "single" | "t1" | "t2" | "t3" | "t4"
    pill: str  # value printed on the medal pill ("" if none)
    unlocked_at: Optional[datetime] = None  # latest unlocked tier timestamp
    first_unlocked_at: Optional[datetime] = None
    current_value: int
    next_threshold: Optional[int] = None
    progress_ratio: float  # 0.0..1.0 towards next tier (1.0 when maxed)
    progress_text: str
    tiers: List[AchievementTierStatus]


class AchievementCategoryInfo(BaseModel):
    """Metadata for one achievement category."""
    id: str
    name: str
    color: str
    unlocked_count: int
    total_count: int


class UserAchievementsResponse(BaseModel):
    """Complete achievements payload for a user profile."""
    user_id: int
    username: str
    unlocked_count: int
    total_count: int
    unlocked_tiers_count: int
    total_tiers_count: int
    categories: List[AchievementCategoryInfo]
    achievements: List[AchievementItem]
    recent_unlocks: List[AchievementItem]


class UnseenAchievementUnlock(BaseModel):
    """A single newly unlocked tier awaiting user notification."""
    id: int
    key: str
    category: str
    category_name: str
    title: str
    description: str
    icon: str
    kind: str
    color: str
    tier: int
    max_tier: int
    display_tier: str
    pill: str
    unlocked_at: datetime


class UnseenAchievementsResponse(BaseModel):
    """Unseen unlocked tiers for the authenticated user."""
    unlocks: List[UnseenAchievementUnlock]


class MarkSeenRequest(BaseModel):
    """IDs of UserAchievement rows to mark as seen (empty = mark all unseen)."""
    ids: Optional[List[int]] = None
