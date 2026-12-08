"""
Shared validation for session exercises linked to a hangboard workout.
"""
from typing import Optional

from fastapi import HTTPException, status
from sqlalchemy.orm import Session

from app.models.user import User
from app.models.workout import HangboardWorkout, HangboardWorkoutBlock


def normalize_exercise_workout(db: Session, user: User, data: dict) -> dict:
    """Validate workout_id/workout_block_id and fill the workout name snapshot.

    Mutates and returns ``data``. It is used by both the web endpoint and the
    offline sync endpoint so the rules stay identical.
    """
    workout_id: Optional[int] = data.get("workout_id")
    block_id: Optional[int] = data.get("workout_block_id")

    if workout_id is None and block_id is None:
        return data

    if workout_id is None:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="workout_id es obligatorio para un bloque de entrenamiento",
        )

    workout = db.query(HangboardWorkout).filter(
        HangboardWorkout.id == workout_id
    ).first()
    if not workout or (not workout.is_system and workout.owner_id != user.id):
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Workout not found",
        )

    if block_id is not None:
        block = db.query(HangboardWorkoutBlock).filter(
            HangboardWorkoutBlock.id == block_id,
            HangboardWorkoutBlock.workout_id == workout.id,
        ).first()
        if not block:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="El bloque no pertenece al entrenamiento",
            )

    if not (data.get("workout_name") or "").strip():
        data["workout_name"] = workout.name

    return data
