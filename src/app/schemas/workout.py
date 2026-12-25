"""
Hangboard workout schemas.
"""
from datetime import datetime
from typing import List, Optional
from urllib.parse import urlparse

from pydantic import BaseModel, ConfigDict, Field, field_validator


class WorkoutBlockBase(BaseModel):
    """One block (exercise) inside a workout."""
    name: str = Field(..., min_length=1, max_length=120)
    exercise_type: str = Field(default="fingerboard", max_length=50)
    notes: Optional[str] = None
    edge_depth_mm: Optional[int] = Field(None, ge=0)
    hand: Optional[str] = Field(None, max_length=10)
    grip: Optional[str] = Field(None, max_length=30)
    added_weight_kg: Optional[float] = None
    body_weight_kg: Optional[float] = Field(None, gt=0)

    sets: int = Field(default=1, ge=1, le=99)
    reps: int = Field(default=1, ge=1, le=99)
    work_seconds: int = Field(default=10, ge=1, le=600)
    rest_seconds: int = Field(default=20, ge=0, le=600)
    set_rest_seconds: int = Field(default=0, ge=0, le=3600)
    rest_after_seconds: int = Field(default=0, ge=0, le=3600)

    media_url: Optional[str] = Field(None, max_length=500)

    @field_validator("media_url")
    @classmethod
    def check_media_url(cls, v: Optional[str]) -> Optional[str]:
        if v is None:
            return None
        cleaned = v.strip()
        if not cleaned:
            return None
        if cleaned.startswith("/data/uploads/") or cleaned.startswith("/static/"):
            return cleaned
        parsed = urlparse(cleaned)
        if parsed.scheme in ("https", "http") and parsed.netloc:
            return cleaned
        raise ValueError("media_url must use https://, http://, or a local /data/uploads/ path")


class WorkoutBlockCreate(WorkoutBlockBase):
    """Block payload. ``id`` is set when updating an existing block."""
    id: Optional[int] = None


class WorkoutBlockResponse(WorkoutBlockBase):
    id: int
    position: int
    created_at: datetime
    updated_at: datetime

    model_config = ConfigDict(from_attributes=True)


class WorkoutBase(BaseModel):
    name: str = Field(..., min_length=1, max_length=120)
    description: Optional[str] = Field(None, max_length=2000)
    prep_seconds: int = Field(default=10, ge=0, le=600)


class WorkoutCreate(WorkoutBase):
    blocks: List[WorkoutBlockCreate] = Field(default_factory=list, max_length=50)


class WorkoutUpdate(BaseModel):
    name: Optional[str] = Field(None, min_length=1, max_length=120)
    description: Optional[str] = Field(None, max_length=2000)
    prep_seconds: Optional[int] = Field(None, ge=0, le=600)
    # When present, the block list replaces the old one; existing ids are kept.
    blocks: Optional[List[WorkoutBlockCreate]] = Field(None, max_length=50)


class WorkoutResponse(WorkoutBase):
    id: int
    owner_id: Optional[int] = None
    is_system: bool = False
    is_archived: bool = False
    source_workout_id: Optional[int] = None
    blocks: List[WorkoutBlockResponse] = Field(default_factory=list)
    total_seconds: int = 0
    created_at: datetime
    updated_at: datetime

    model_config = ConfigDict(from_attributes=True)
