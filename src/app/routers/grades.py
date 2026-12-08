"""
Grades router - CRUD for gym grades/difficulty levels.
"""
from typing import List, Optional
from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy.orm import Session

from app.db.base import get_db
from app.core.deps import get_current_user, get_current_admin
from app.core.permissions import can_edit_gym
from app.models.user import User
from app.models.gym import Gym
from app.models.board import BoardType, Discipline, GymBoard
from app.models.grade import Grade
from app.schemas.grade import GradeCreate, GradeResponse, GradeUpdate, BulkGradeCreate
from app.services.ascent_scope import validate_grade_scope

router = APIRouter(prefix="/grades", tags=["Grades"])


def _require_editable_gym(user: User, gym: Gym) -> None:
    """Grades are part of a gym's configuration, so the gym rule applies."""
    if not can_edit_gym(user, gym):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="This gym is verified: only admins can edit its grades",
        )


def _require_gym_board(db: Session, gym_id: int, board_type: BoardType) -> None:
    """Board grades must point to a board the gym actually has."""
    board = db.query(GymBoard).filter(
        GymBoard.gym_id == gym_id,
        GymBoard.board_type == board_type,
        GymBoard.is_active.is_(True),
    ).first()
    if not board:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="El gimnasio no tiene esa placa registrada",
        )


def _label_key(label: str) -> str:
    """Comparison key for grade labels: trimmed and case-insensitive."""
    return (label or "").strip().casefold()


def _find_duplicate(
    db: Session,
    gym_id: int,
    label: str,
    discipline: Discipline,
    board_type: Optional[BoardType],
    exclude_id: Optional[int] = None,
) -> Optional[Grade]:
    """Find a grade of the same gym, discipline and board family.

    SQLite's lower() does not fold accents, so compare in Python. A gym has a
    handful of grades, so this is cheap.
    """
    key = _label_key(label)
    if not key:
        return None

    for grade in db.query(Grade).filter(Grade.gym_id == gym_id).all():
        if exclude_id is not None and grade.id == exclude_id:
            continue
        if (grade.discipline or Discipline.BOULDER) != discipline:
            continue
        if grade.board_type != board_type:
            continue
        if _label_key(grade.label) == key:
            return grade
    return None


def _reject_duplicate(
    db: Session,
    gym_id: int,
    label: str,
    discipline: Discipline,
    board_type: Optional[BoardType],
    exclude_id: Optional[int] = None,
) -> None:
    dup = _find_duplicate(
        db, gym_id, label, discipline, board_type, exclude_id=exclude_id
    )
    if dup is None:
        return
    if dup.is_active:
        detail = f'Ya existe un grado con el nombre "{dup.label}" en este gimnasio'
    else:
        detail = (
            f'Ya existe un grado archivado con el nombre "{dup.label}"; '
            "un administrador puede restaurarlo"
        )
    raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail=detail)


@router.post("", response_model=GradeResponse, status_code=status.HTTP_201_CREATED)
def create_grade(
    grade_data: GradeCreate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Create a new grade for a gym.
    """
    # Verify gym exists
    gym = db.query(Gym).filter(Gym.id == grade_data.gym_id).first()
    if not gym:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Gym not found"
        )

    _require_editable_gym(current_user, gym)

    data = grade_data.model_dump()
    data["label"] = data["label"].strip()
    if not data["label"]:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="El nombre del grado no puede estar vacío",
        )

    discipline = data.get("discipline") or Discipline.BOULDER
    board_type = data.get("board_type")
    validate_grade_scope(discipline, board_type)
    if discipline == Discipline.BOARD:
        _require_gym_board(db, gym.id, board_type)

    _reject_duplicate(db, gym.id, data["label"], discipline, board_type)

    grade = Grade(**data)
    db.add(grade)
    db.commit()
    db.refresh(grade)
    
    return grade


@router.get("/{grade_id}", response_model=GradeResponse)
def get_grade(grade_id: int, db: Session = Depends(get_db)):
    """
    Get a specific grade.
    """
    grade = db.query(Grade).filter(Grade.id == grade_id).first()
    
    if not grade:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Grade not found"
        )
    
    return grade


@router.patch("/{grade_id}", response_model=GradeResponse)
def update_grade(
    grade_id: int,
    grade_data: GradeUpdate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Update a grade.
    """
    grade = db.query(Grade).filter(Grade.id == grade_id).first()
    
    if not grade:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Grade not found"
        )

    gym = db.query(Gym).filter(Gym.id == grade.gym_id).first()
    _require_editable_gym(current_user, gym)
    
    update_data = grade_data.model_dump(exclude_unset=True)

    target_discipline = update_data.get("discipline", grade.discipline or Discipline.BOULDER)
    if "board_type" in update_data:
        target_board_type = update_data["board_type"]
    elif "discipline" in update_data and target_discipline != Discipline.BOARD:
        target_board_type = None
    else:
        target_board_type = grade.board_type

    scope_changed = (
        target_discipline != (grade.discipline or Discipline.BOULDER)
        or target_board_type != grade.board_type
    )
    if scope_changed and grade.ascents:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=(
                "No se puede cambiar el tipo de un grado que ya tiene "
                "actividades registradas"
            ),
        )

    validate_grade_scope(target_discipline, target_board_type)
    if target_discipline == Discipline.BOARD:
        _require_gym_board(db, grade.gym_id, target_board_type)
    update_data["discipline"] = target_discipline
    update_data["board_type"] = target_board_type

    if update_data.get("label") is not None:
        new_label = update_data["label"].strip()
        if not new_label:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="El nombre del grado no puede estar vacío",
            )
        update_data["label"] = new_label

        # Solo comprobar si el nombre cambia. Los gimnasios con duplicados
        # heredados tienen que poder editarse (por ejemplo, para quitar los
        # repetidos) sin que el chequeo choque con los que se van a borrar.
        if _label_key(new_label) != _label_key(grade.label):
            _reject_duplicate(
                db,
                grade.gym_id,
                new_label,
                target_discipline,
                target_board_type,
                exclude_id=grade.id,
            )

    for field, value in update_data.items():
        setattr(grade, field, value)
    
    db.commit()
    db.refresh(grade)
    
    return grade


@router.delete("/{grade_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_grade(
    grade_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Delete a grade.

    Refused while ascents reference it: deleting a grade cascades to those
    ascents, which would silently destroy climbing history.
    """
    grade = db.query(Grade).filter(Grade.id == grade_id).first()
    
    if not grade:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Grade not found"
        )

    gym = db.query(Gym).filter(Gym.id == grade.gym_id).first()
    _require_editable_gym(current_user, gym)

    from app.models.ascent import Ascent
    from app.models.competition import CompetitionPoint

    ascents = db.query(Ascent).filter(Ascent.grade_id == grade.id).count()
    points = db.query(CompetitionPoint).filter(
        CompetitionPoint.grade_id == grade.id
    ).count()

    if ascents or points:
        # Keep the row so historical ascents and league points still resolve
        # their label and colour; just hide it from new activity.
        grade.is_active = False
        db.commit()
        return

    db.delete(grade)
    db.commit()


@router.post("/bulk", response_model=List[GradeResponse], status_code=status.HTTP_201_CREATED)
def create_grades_bulk(
    bulk_data: BulkGradeCreate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Create multiple grades at once (useful for setting up a new gym).
    """
    if not bulk_data.grades:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="No grades provided"
        )
    
    # Verify gym exists
    gym = db.query(Gym).filter(Gym.id == bulk_data.gym_id).first()
    if not gym:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Gym not found"
        )

    _require_editable_gym(current_user, gym)

    rows = []
    seen = set()
    for item in bulk_data.grades:
        row = item.model_dump()
        row["label"] = row["label"].strip()
        if not row["label"]:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="El nombre de un grado no puede estar vacío",
            )

        discipline = row.get("discipline") or Discipline.BOULDER
        board_type = row.get("board_type")
        validate_grade_scope(discipline, board_type)
        if discipline == Discipline.BOARD:
            _require_gym_board(db, gym.id, board_type)

        key = (_label_key(row["label"]), discipline, board_type)
        if key in seen:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=f'El grado "{row["label"]}" está repetido en la lista',
            )
        seen.add(key)

        _reject_duplicate(db, bulk_data.gym_id, row["label"], discipline, board_type)
        rows.append(row)

    grades = [
        Grade(gym_id=bulk_data.gym_id, **row)
        for row in rows
    ]
    db.add_all(grades)
    db.commit()
    
    for grade in grades:
        db.refresh(grade)
    
    return grades


@router.post("/{grade_id}/restore", response_model=GradeResponse)
def restore_grade(
    grade_id: int,
    db: Session = Depends(get_db),
    current_admin: User = Depends(get_current_admin),
):
    """
    Restore an archived grade (admin only).

    It becomes selectable again for new ascents; the history that already
    used it keeps pointing to the same row.
    """
    grade = db.query(Grade).filter(Grade.id == grade_id).first()

    if not grade:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Grade not found",
        )

    if grade.is_active:
        return grade

    _reject_duplicate(
        db,
        grade.gym_id,
        grade.label,
        grade.discipline or Discipline.BOULDER,
        grade.board_type,
        exclude_id=grade.id,
    )

    grade.is_active = True
    db.commit()
    db.refresh(grade)

    return grade
