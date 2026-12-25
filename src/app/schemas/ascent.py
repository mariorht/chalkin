"""
Ascent schemas for request/response validation.
"""
from datetime import datetime
from typing import Optional
from urllib.parse import urlparse
from pydantic import BaseModel, Field, ConfigDict, field_validator
from enum import Enum

from app.models.board import BoardType


def _validate_safe_url(value: Optional[str]) -> Optional[str]:
    if value is None:
        return None
    cleaned = value.strip()
    if not cleaned:
        return None
    if cleaned.startswith("/data/uploads/") or cleaned.startswith("/static/"):
        return cleaned
    parsed = urlparse(cleaned)
    if parsed.scheme in ("https", "http") and parsed.netloc:
        return cleaned
    raise ValueError("URL must use https://, http://, or a local /data/uploads/ path")


class AscentStatus(str, Enum):
    """Status of an ascent attempt."""
    FLASH = "flash"
    SEND = "send"
    REPEAT = "repeat"
    PROJECT = "project"
    ATTEMPT = "attempt"


class AscentBase(BaseModel):
    """Base ascent schema with common fields."""
    grade_id: int
    status: AscentStatus = AscentStatus.SEND
    attempts: int = Field(default=1, ge=1)
    notes: Optional[str] = None
    photo_url: Optional[str] = Field(None, max_length=500)
    # Board ascents: problem name, board family and wall angle. Boulder and
    # rope ascents must leave them empty (the router enforces it).
    board_type: Optional[BoardType] = None
    climb_name: Optional[str] = Field(None, max_length=200)
    angle: Optional[int] = Field(None, ge=-45, le=90)
    # Client-generated idempotency key for offline-first sync.
    client_uuid: Optional[str] = Field(None, max_length=36)
    # When set, the ascent scores for that competition (league block).
    competition_id: Optional[int] = None
    # League block number within its week (1..N). Required when tagging.
    competition_block: Optional[int] = Field(None, ge=1, le=999)

    @field_validator("photo_url")
    @classmethod
    def check_photo_url(cls, v: Optional[str]) -> Optional[str]:
        return _validate_safe_url(v)


class AscentCreate(AscentBase):
    """Schema for creating a new ascent."""
    pass


class AscentUpdate(BaseModel):
    """Schema for updating ascent info."""
    grade_id: Optional[int] = None
    status: Optional[AscentStatus] = None
    attempts: Optional[int] = Field(None, ge=1)
    notes: Optional[str] = None
    photo_url: Optional[str] = Field(None, max_length=500)
    board_type: Optional[BoardType] = None
    climb_name: Optional[str] = Field(None, max_length=200)
    angle: Optional[int] = Field(None, ge=-45, le=90)
    client_uuid: Optional[str] = Field(None, max_length=36)
    competition_id: Optional[int] = None
    competition_block: Optional[int] = Field(None, ge=1, le=999)

    @field_validator("photo_url")
    @classmethod
    def check_photo_url(cls, v: Optional[str]) -> Optional[str]:
        return _validate_safe_url(v)


class AscentResponse(AscentBase):
    """Schema for ascent responses."""
    id: int
    session_id: int
    created_at: datetime

    model_config = ConfigDict(from_attributes=True)


class AscentWithGrade(AscentResponse):
    """Schema for ascent with grade details."""
    grade_label: str
    grade_color_hex: Optional[str] = None
    relative_difficulty: float
    discipline: str = "boulder"

    model_config = ConfigDict(from_attributes=True)
