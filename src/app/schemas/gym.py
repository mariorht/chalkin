"""
Gym schemas for request/response validation.
"""
from datetime import datetime
from typing import Optional, List
from pydantic import BaseModel, Field, ConfigDict
from enum import Enum


class GradingSystemType(str, Enum):
    """Types of grading systems used by gyms."""
    COLORS = "colors"
    V_SCALE = "v-scale"
    FONT_SCALE = "font-scale"
    CIRCUIT = "circuit"
    CUSTOM = "custom"


class GymBase(BaseModel):
    """Base gym schema with common fields."""
    name: str = Field(..., min_length=1, max_length=100)
    location: Optional[str] = Field(None, max_length=255)
    latitude: Optional[float] = Field(None, ge=-90, le=90)
    longitude: Optional[float] = Field(None, ge=-180, le=180)
    grading_system_type: GradingSystemType = GradingSystemType.COLORS
    # Whether the gym has rope climbing (top rope / lead).
    has_rope: bool = False


class GymCreate(GymBase):
    """Schema for creating a new gym."""
    pass


class GymUpdate(BaseModel):
    """Schema for updating gym info."""
    name: Optional[str] = Field(None, min_length=1, max_length=100)
    location: Optional[str] = Field(None, max_length=255)
    latitude: Optional[float] = Field(None, ge=-90, le=90)
    longitude: Optional[float] = Field(None, ge=-180, le=180)
    grading_system_type: Optional[GradingSystemType] = None
    has_rope: Optional[bool] = None


class GymResponse(GymBase):
    """Schema for gym responses."""
    id: int
    is_verified: bool = False
    verified_at: Optional[datetime] = None
    created_at: datetime
    updated_at: datetime

    model_config = ConfigDict(from_attributes=True)


class GymVerificationUpdate(BaseModel):
    """Admin-only payload to verify or unverify a gym."""
    is_verified: bool


class GymWithGrades(GymResponse):
    """Schema for gym with its grades and boards included."""
    grades: List["GradeResponse"] = []
    boards: List["BoardResponse"] = []

    model_config = ConfigDict(from_attributes=True)


# Forward reference resolution
from app.schemas.grade import GradeResponse
from app.schemas.board import GymBoardResponse as BoardResponse
GymWithGrades.model_rebuild()
