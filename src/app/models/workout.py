"""
Hangboard workout templates.

A workout is a reusable routine: an ordered list of blocks (exercises) with
sets, reps and timing. It is independent from sessions; when a user runs it,
the completed blocks are logged as session exercises.
"""
from datetime import datetime

from sqlalchemy import (
    Boolean,
    Column,
    DateTime,
    Float,
    ForeignKey,
    Integer,
    String,
    Text,
)
from sqlalchemy.orm import relationship

from app.db.base import Base


class HangboardWorkout(Base):
    """A reusable hangboard/fingerboard routine."""

    __tablename__ = "hangboard_workouts"

    id = Column(Integer, primary_key=True, index=True)
    # NULL for Chalkin's system templates. Personal templates point to their
    # owner.
    owner_id = Column(
        Integer,
        ForeignKey("users.id", ondelete="CASCADE"),
        nullable=True,
        index=True,
    )
    name = Column(String(120), nullable=False)
    description = Column(Text, nullable=True)
    prep_seconds = Column(Integer, default=10, nullable=False)

    is_system = Column(Boolean, default=False, nullable=False, index=True)
    is_archived = Column(Boolean, default=False, nullable=False, index=True)

    # When a user duplicates a system/another template, keep the origin.
    source_workout_id = Column(
        Integer,
        ForeignKey("hangboard_workouts.id", ondelete="SET NULL"),
        nullable=True,
    )

    created_at = Column(DateTime, default=datetime.utcnow)
    updated_at = Column(DateTime, default=datetime.utcnow, onupdate=datetime.utcnow)

    owner = relationship("User")
    blocks = relationship(
        "HangboardWorkoutBlock",
        back_populates="workout",
        cascade="all, delete-orphan",
        order_by="HangboardWorkoutBlock.position",
    )

    def __repr__(self):
        return f"<HangboardWorkout {self.name} system={self.is_system}>"


class HangboardWorkoutBlock(Base):
    """One exercise inside a workout, with its own timing pattern."""

    __tablename__ = "hangboard_workout_blocks"

    id = Column(Integer, primary_key=True, index=True)
    workout_id = Column(
        Integer,
        ForeignKey("hangboard_workouts.id", ondelete="CASCADE"),
        nullable=False,
        index=True,
    )
    position = Column(Integer, default=1, nullable=False)

    name = Column(String(120), nullable=False)
    exercise_type = Column(String(50), default="fingerboard", nullable=False)
    notes = Column(Text, nullable=True)

    # Fingerboard context, same vocabulary as session_exercises.
    edge_depth_mm = Column(Integer, nullable=True)
    hand = Column(String(10), nullable=True)
    grip = Column(String(30), nullable=True)
    added_weight_kg = Column(Float, nullable=True)
    body_weight_kg = Column(Float, nullable=True)

    # Timing pattern.
    sets = Column(Integer, default=1, nullable=False)
    reps = Column(Integer, default=1, nullable=False)
    work_seconds = Column(Integer, default=10, nullable=False)
    rest_seconds = Column(Integer, default=20, nullable=False)
    set_rest_seconds = Column(Integer, default=0, nullable=False)
    rest_after_seconds = Column(Integer, default=0, nullable=False)

    # Optional image/video demo.
    media_url = Column(String(500), nullable=True)

    created_at = Column(DateTime, default=datetime.utcnow)
    updated_at = Column(DateTime, default=datetime.utcnow, onupdate=datetime.utcnow)

    workout = relationship("HangboardWorkout", back_populates="blocks")

    def __repr__(self):
        return f"<HangboardWorkoutBlock {self.position}: {self.name}>"
