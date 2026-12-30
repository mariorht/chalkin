"""
Board model - LED training boards installed at a gym.

A gym can list the boards it has (Kilter, MoonBoard, Tension, Shiny Wall...)
as information only. Chalkin does not talk to the boards: ascents logged on a
board are entered by hand and keep their own grade type.
"""
from datetime import datetime
import enum

from sqlalchemy import Boolean, Column, DateTime, Enum, ForeignKey, Integer, String, UniqueConstraint
from sqlalchemy.orm import relationship

from app.db.base import Base


class BoardType(str, enum.Enum):
    """Board families Chalkin knows about."""
    KILTER = "kilter"
    MOONBOARD = "moonboard"
    TENSION = "tension"
    SHINY_WALL = "shiny_wall"
    QUANTUM = "quantum"
    OTHER = "other"


class BoardGradingSystem(str, enum.Enum):
    """Grading system used by a board."""
    V_SCALE = "v-scale"
    FONT_SCALE = "font-scale"
    CUSTOM = "custom"


class Discipline(str, enum.Enum):
    """What kind of climbing an ascent or grade belongs to."""
    BOULDER = "boulder"
    ROPE = "rope"
    BOARD = "board"


# Default grading system per board family. The gym can change it afterwards.
DEFAULT_BOARD_GRADING = {
    BoardType.KILTER: BoardGradingSystem.V_SCALE,
    BoardType.TENSION: BoardGradingSystem.V_SCALE,
    BoardType.MOONBOARD: BoardGradingSystem.FONT_SCALE,
    BoardType.SHINY_WALL: BoardGradingSystem.FONT_SCALE,
    BoardType.QUANTUM: BoardGradingSystem.V_SCALE,
    BoardType.OTHER: BoardGradingSystem.V_SCALE,
}


class GymBoard(Base):
    """A board installed at a gym. One row per board type per gym."""

    __tablename__ = "gym_boards"

    id = Column(Integer, primary_key=True, index=True)
    gym_id = Column(Integer, ForeignKey("gyms.id"), nullable=False, index=True)
    board_type = Column(Enum(BoardType), nullable=False)
    grading_system = Column(
        Enum(BoardGradingSystem),
        default=BoardGradingSystem.V_SCALE,
        nullable=False,
    )
    # Archived boards stay in the database so old ascents keep their context.
    is_active = Column(Boolean, default=True, nullable=False, index=True)

    created_at = Column(DateTime, default=datetime.utcnow)
    updated_at = Column(DateTime, default=datetime.utcnow, onupdate=datetime.utcnow)

    gym = relationship("Gym", back_populates="boards")

    __table_args__ = (
        UniqueConstraint("gym_id", "board_type", name="uq_gym_boards_gym_type"),
    )

    def __repr__(self):
        return f"<GymBoard {self.board_type.value} @ gym {self.gym_id}>"
