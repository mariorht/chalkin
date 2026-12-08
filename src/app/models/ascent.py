"""
Ascent model - individual boulder problems climbed.
"""
from datetime import datetime
from sqlalchemy import Column, Integer, String, DateTime, ForeignKey, Enum, Text, UniqueConstraint
from sqlalchemy.orm import relationship
import enum


from app.db.base import Base
from app.models.board import BoardType


class AscentStatus(str, enum.Enum):
    """Status of an ascent attempt."""
    FLASH = "flash"           # First try, no beta
    SEND = "send"             # Completed (encadenado)
    REPEAT = "repeat"         # Done it before, did it again
    PROJECT = "project"       # Attempted but not completed
    ATTEMPT = "attempt"       # Just tried, for logging volume


class Ascent(Base):
    """
    Ascent entity - a single boulder problem climbed.
    
    This is the core tracking unit - each time you climb a boulder,
    you log an ascent.
    """
    
    __tablename__ = "ascents"
    
    id = Column(Integer, primary_key=True, index=True)
    session_id = Column(Integer, ForeignKey("sessions.id"), nullable=False)
    grade_id = Column(Integer, ForeignKey("grades.id"), nullable=False)
    
    # Ascent details
    status = Column(Enum(AscentStatus), default=AscentStatus.SEND, nullable=False)

    # Board ascents are entered by hand: the problem name, the board family and
    # the wall angle. For boulder/rope ascents these stay NULL.
    board_type = Column(Enum(BoardType), nullable=True, index=True)
    climb_name = Column(String(200), nullable=True)
    angle = Column(Integer, nullable=True)
    
    # Optional: number of attempts before sending
    attempts = Column(Integer, default=1)

    # Client-generated idempotency key for offline sync.
    client_uuid = Column(String(36), nullable=True, index=True)
    
    # Optional: photo of the boulder
    photo_url = Column(String(500), nullable=True)
    
    # Optional: notes about the climb
    notes = Column(Text, nullable=True)

    # Competition (league) tagging. When set, this ascent scores points for
    # that competition. The id doubles as the flag (NULL = not a league block).
    competition_id = Column(
        Integer, ForeignKey("competitions.id", ondelete="SET NULL"), nullable=True, index=True
    )
    # League block number within its week (1..N, restarts every week).
    competition_block = Column(Integer, nullable=True)

    # Metadata
    created_at = Column(DateTime, default=datetime.utcnow)
    
    # Relationships
    session = relationship("Session", back_populates="ascents")
    grade = relationship("Grade", back_populates="ascents")
    competition = relationship("Competition")
    
    __table_args__ = (
        UniqueConstraint(
            "session_id", "client_uuid", name="uq_ascents_session_client_uuid"
        ),
    )

    def __repr__(self):
        return f"<Ascent {self.id} - {self.status.value}>"
