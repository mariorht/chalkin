"""
Gym board schemas - LED boards installed at a gym (information only).
"""
from datetime import datetime
from typing import Optional

from pydantic import BaseModel, ConfigDict, Field

from app.models.board import BoardGradingSystem, BoardType


class GymBoardBase(BaseModel):
    """Base board schema."""
    board_type: BoardType
    grading_system: Optional[BoardGradingSystem] = None
    is_active: bool = True


class GymBoardCreate(GymBoardBase):
    """Payload to add a board to a gym."""


class GymBoardUpdate(BaseModel):
    """Payload to change a gym board."""
    grading_system: Optional[BoardGradingSystem] = None
    is_active: Optional[bool] = None


class GymBoardResponse(GymBoardBase):
    """Board as returned by the API."""
    id: int
    gym_id: int
    grading_system: BoardGradingSystem
    created_at: datetime
    updated_at: datetime

    model_config = ConfigDict(from_attributes=True)
