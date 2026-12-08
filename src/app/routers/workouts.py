"""
Hangboard workout templates router.

System templates are read-only. Users can create, edit, archive and duplicate
their own routines.
"""
from typing import List, Optional

from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy import or_
from sqlalchemy.orm import Session, selectinload

from app.core.deps import get_current_user
from app.db.base import get_db
from app.models.user import User
from app.models.session_exercise import SessionExercise
from app.models.workout import HangboardWorkout, HangboardWorkoutBlock
from app.schemas.workout import (
    WorkoutBlockCreate,
    WorkoutCreate,
    WorkoutResponse,
    WorkoutUpdate,
)
from app.services.workout_defaults import seed_system_workouts

router = APIRouter(prefix="/workouts", tags=["Workouts"])


def _block_payload(block: WorkoutBlockCreate) -> dict:
    return block.model_dump(exclude={"id"})


def total_seconds(workout: HangboardWorkout) -> int:
    """Estimated duration of a workout, including rests."""
    total = max(0, workout.prep_seconds or 0)
    # Every block after the first starts with a short preparation countdown
    # after the automatic pause at the end of the previous block.
    blocks = list(workout.blocks)
    if len(blocks) > 1:
        total += 10 * (len(blocks) - 1)
    for block in blocks:
        sets = max(0, block.sets or 0)
        reps = max(0, block.reps or 0)
        total += sets * reps * max(0, block.work_seconds or 0)
        total += sets * max(0, reps - 1) * max(0, block.rest_seconds or 0)
        total += max(0, sets - 1) * max(0, block.set_rest_seconds or 0)
        total += max(0, block.rest_after_seconds or 0)
    return total


def response_for(workout: HangboardWorkout) -> WorkoutResponse:
    return WorkoutResponse.model_validate(workout).model_copy(
        update={"total_seconds": total_seconds(workout)}
    )


def _visible_workout(
    db: Session, workout_id: int, user: User, include_archived: bool = False
) -> HangboardWorkout:
    workout = (
        db.query(HangboardWorkout)
        .options(selectinload(HangboardWorkout.blocks))
        .filter(HangboardWorkout.id == workout_id)
        .first()
    )
    if workout is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Workout not found",
        )
    if not workout.is_system and workout.owner_id != user.id:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Workout not found",
        )
    if workout.is_archived and not include_archived:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Workout not found",
        )
    return workout


def _require_owner(workout: HangboardWorkout, user: User) -> None:
    if workout.is_system:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Las plantillas del sistema no se pueden editar; duplícalas",
        )
    if workout.owner_id != user.id:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="No puedes editar este entrenamiento",
        )


def _replace_blocks(
    db: Session, workout: HangboardWorkout, blocks: List[WorkoutBlockCreate]
) -> None:
    existing = {block.id: block for block in workout.blocks}
    kept_ids = set()

    for position, payload in enumerate(blocks, start=1):
        if payload.id is not None:
            row = existing.get(payload.id)
            if row is None:
                raise HTTPException(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    detail=f"El bloque {payload.id} no pertenece a este entrenamiento",
                )
            for field, value in _block_payload(payload).items():
                setattr(row, field, value)
            row.position = position
            kept_ids.add(row.id)
        else:
            row = HangboardWorkoutBlock(
                workout_id=workout.id,
                position=position,
                **_block_payload(payload),
            )
            db.add(row)
            db.flush()
            kept_ids.add(row.id)

    for block_id, row in existing.items():
        if block_id not in kept_ids:
            # Keep historical session exercises, but drop the link to a block
            # that is about to disappear.
            db.query(SessionExercise).filter(
                SessionExercise.workout_block_id == block_id
            ).update(
                {SessionExercise.workout_block_id: None},
                synchronize_session=False,
            )
            db.delete(row)


@router.get("", response_model=List[WorkoutResponse])
def list_workouts(
    scope: str = "all",
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    """List system templates and the current user's own templates."""
    if scope in ("all", "system"):
        has_system = (
            db.query(HangboardWorkout.id)
            .filter(HangboardWorkout.is_system.is_(True))
            .first()
        )
        if has_system is None:
            seed_system_workouts(db)
            db.commit()

    query = (
        db.query(HangboardWorkout)
        .options(selectinload(HangboardWorkout.blocks))
        .filter(HangboardWorkout.is_archived.is_(False))
    )
    if scope == "system":
        query = query.filter(HangboardWorkout.is_system.is_(True))
    elif scope == "mine":
        query = query.filter(HangboardWorkout.owner_id == current_user.id)
    elif scope != "all":
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="scope debe ser all, system o mine",
        )
    else:
        query = query.filter(
            or_(
                HangboardWorkout.is_system.is_(True),
                HangboardWorkout.owner_id == current_user.id,
            )
        )

    workouts = query.order_by(
        HangboardWorkout.is_system.desc(),
        HangboardWorkout.name.asc(),
    ).all()
    return [response_for(workout) for workout in workouts]


@router.post("", response_model=WorkoutResponse, status_code=status.HTTP_201_CREATED)
def create_workout(
    payload: WorkoutCreate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    """Create a personal workout template."""
    workout = HangboardWorkout(
        owner_id=current_user.id,
        name=payload.name.strip(),
        description=payload.description,
        prep_seconds=payload.prep_seconds,
        is_system=False,
        is_archived=False,
    )
    if not workout.name:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="El nombre del entrenamiento es obligatorio",
        )
    db.add(workout)
    db.flush()
    _replace_blocks(db, workout, payload.blocks)
    db.commit()
    db.refresh(workout)
    return response_for(workout)


@router.get("/{workout_id}", response_model=WorkoutResponse)
def get_workout(
    workout_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    workout = _visible_workout(db, workout_id, current_user)
    return response_for(workout)


@router.patch("/{workout_id}", response_model=WorkoutResponse)
def update_workout(
    workout_id: int,
    payload: WorkoutUpdate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    workout = _visible_workout(db, workout_id, current_user)
    _require_owner(workout, current_user)

    data = payload.model_dump(exclude_unset=True)
    blocks = data.pop("blocks", None)
    if data.get("name") is not None:
        data["name"] = data["name"].strip()
        if not data["name"]:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="El nombre del entrenamiento es obligatorio",
            )
    for field, value in data.items():
        setattr(workout, field, value)

    if blocks is not None:
        _replace_blocks(db, workout, payload.blocks or [])

    db.commit()
    db.refresh(workout)
    return response_for(workout)


@router.delete("/{workout_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_workout(
    workout_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    """Archive a personal workout, keeping session history intact."""
    workout = _visible_workout(db, workout_id, current_user)
    _require_owner(workout, current_user)
    workout.is_archived = True
    db.commit()
    return None


@router.post(
    "/{workout_id}/duplicate",
    response_model=WorkoutResponse,
    status_code=status.HTTP_201_CREATED,
)
def duplicate_workout(
    workout_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    """Copy a system/own workout into a personal, editable template."""
    source = _visible_workout(db, workout_id, current_user)
    base_name = f"Copia de {source.name}"
    workout = HangboardWorkout(
        owner_id=current_user.id,
        name=base_name[:120],
        description=source.description,
        prep_seconds=source.prep_seconds,
        is_system=False,
        is_archived=False,
        source_workout_id=source.id,
    )
    db.add(workout)
    db.flush()

    for position, block in enumerate(source.blocks, start=1):
        db.add(
            HangboardWorkoutBlock(
                workout_id=workout.id,
                position=position,
                name=block.name,
                exercise_type=block.exercise_type,
                notes=block.notes,
                edge_depth_mm=block.edge_depth_mm,
                hand=block.hand,
                grip=block.grip,
                added_weight_kg=block.added_weight_kg,
                body_weight_kg=block.body_weight_kg,
                sets=block.sets,
                reps=block.reps,
                work_seconds=block.work_seconds,
                rest_seconds=block.rest_seconds,
                set_rest_seconds=block.set_rest_seconds,
                rest_after_seconds=block.rest_after_seconds,
                media_url=block.media_url,
            )
        )

    db.commit()
    db.refresh(workout)
    return response_for(workout)
