"""
Session schemas for request/response validation.
"""
from datetime import datetime, date as date_type
from typing import Optional, List
from pydantic import BaseModel, Field, ConfigDict

from app.models.session import ActivityType


class SessionBase(BaseModel):
    """Base session schema with common fields."""
    # gym_id is required for GYM activities and must be absent for HOME ones.
    gym_id: Optional[int] = None
    activity_type: ActivityType = ActivityType.GYM
    date: date_type = Field(default_factory=date_type.today)
    title: Optional[str] = None
    subtitle: Optional[str] = None
    notes: Optional[str] = None
    # Client-generated idempotency key for offline-first sync.
    client_uuid: Optional[str] = Field(None, max_length=36)


class SessionCreate(SessionBase):
    """Schema for creating a new session."""
    # Real timestamps for sessions recorded offline. The server fills them with
    # its own clock when omitted (web flow).
    started_at: Optional[datetime] = None
    ended_at: Optional[datetime] = None


class SessionUpdate(BaseModel):
    """Schema for updating session info."""
    gym_id: Optional[int] = None
    activity_type: Optional[ActivityType] = None
    date: Optional[date_type] = None
    title: Optional[str] = None
    subtitle: Optional[str] = None
    notes: Optional[str] = None
    started_at: Optional[datetime] = None
    ended_at: Optional[datetime] = None


class SessionResponse(SessionBase):
    """Schema for session responses."""
    id: int
    user_id: int
    title: Optional[str] = None
    subtitle: Optional[str] = None
    started_at: datetime
    ended_at: Optional[datetime] = None
    strava_activity_id: Optional[int] = None
    created_at: datetime
    updated_at: datetime
    
    # Extended fields for UI
    gym_name: Optional[str] = None
    gym_location: Optional[str] = None
    total_ascents: int = 0
    flashes: int = 0
    sends: int = 0
    max_grade_label: Optional[str] = None

    # Breakdown by discipline (a session can mix boulders, rope and boards).
    boulder_ascents: int = 0
    rope_ascents: int = 0
    board_ascents: int = 0
    max_boulder_grade: Optional[str] = None
    max_rope_grade: Optional[str] = None
    max_board_grade: Optional[str] = None

    model_config = ConfigDict(from_attributes=True)


class SessionWithAscents(SessionResponse):
    """Schema for session with all ascents included."""
    ascents: List["AscentResponse"] = []
    exercises: List["SessionExerciseResponse"] = []
    
    # Computed summary fields
    total_ascents: int = 0
    sends: int = 0
    flashes: int = 0
    projects: int = 0
    
    # Owner info (for viewing friend's sessions)
    owner_username: Optional[str] = None
    is_own: bool = True

    model_config = ConfigDict(from_attributes=True)


class SessionSummary(BaseModel):
    """Quick summary of a session."""
    id: int
    date: date_type
    gym_name: Optional[str] = None
    total_ascents: int
    max_grade_label: Optional[str] = None


# Forward reference resolution
from app.schemas.ascent import AscentResponse
from app.schemas.session_exercise import SessionExerciseResponse
SessionWithAscents.model_rebuild()
