"""
Gyms router - CRUD for climbing gyms.
"""
from typing import List, Optional
from fastapi import APIRouter, Depends, HTTPException, status, Query
from sqlalchemy.orm import Session

from app.db.base import get_db
from app.core.deps import get_current_user, get_optional_user
from app.core.permissions import can_delete_gym, can_edit_gym
from app.models.user import User
from app.models.gym import Gym
from app.models.board import (
    DEFAULT_BOARD_GRADING,
    BoardGradingSystem,
    BoardType,
    Discipline,
    GymBoard,
)
from app.models.grade import Grade
from app.schemas.gym import GymCreate, GymResponse, GymUpdate, GymWithGrades
from app.schemas.grade import GradeResponse
from app.schemas.board import GymBoardCreate, GymBoardResponse, GymBoardUpdate
from app.services.grade_defaults import seed_default_grades

router = APIRouter(prefix="/gyms", tags=["Gyms"])


def _parse_discipline(value: Optional[str]) -> Optional[Discipline]:
    """Parse a discipline query value.

    ``None``/empty means boulder (backwards compatible default); ``all`` means
    no filter.
    """
    if value in (None, ""):
        return Discipline.BOULDER
    if value == "all":
        return None
    try:
        return Discipline(value)
    except ValueError:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Disciplina no válida",
        )


def _gym_payload(gym: Gym, grades: List[Grade], boards: List[GymBoard]) -> dict:
    """Serialize a gym with the requested grades and its boards."""
    return {
        "id": gym.id,
        "name": gym.name,
        "location": gym.location,
        "latitude": gym.latitude,
        "longitude": gym.longitude,
        "grading_system_type": gym.grading_system_type,
        "has_rope": gym.has_rope,
        "is_verified": gym.is_verified,
        "verified_at": gym.verified_at,
        "created_at": gym.created_at,
        "updated_at": gym.updated_at,
        "grades": grades,
        "boards": boards,
    }


@router.get("", response_model=List[GymResponse])
def list_gyms(
    skip: int = Query(0, ge=0),
    limit: int = Query(100, ge=1, le=100),
    search: Optional[str] = None,
    db: Session = Depends(get_db)
):
    """
    List all gyms, optionally filtered by search term.
    """
    query = db.query(Gym)
    
    if search:
        query = query.filter(
            Gym.name.ilike(f"%{search}%") | 
            Gym.location.ilike(f"%{search}%")
        )
    
    gyms = query.offset(skip).limit(limit).all()
    return gyms


@router.get("/details", response_model=List[GymWithGrades])
def list_gyms_with_details(
    skip: int = Query(0, ge=0),
    limit: int = Query(100, ge=1, le=100),
    search: Optional[str] = None,
    db: Session = Depends(get_db),
):
    """List gyms with their active boulder grades and active boards in 3 constant SQL queries."""
    query = db.query(Gym)
    if search:
        query = query.filter(
            Gym.name.ilike(f"%{search}%") | Gym.location.ilike(f"%{search}%")
        )
    gyms = query.offset(skip).limit(limit).all()
    if not gyms:
        return []

    gym_ids = [g.id for g in gyms]
    grades_by_gym: dict[int, list[Grade]] = {}
    for grade in (
        db.query(Grade)
        .filter(
            Grade.gym_id.in_(gym_ids),
            Grade.discipline == Discipline.BOULDER,
            Grade.is_active == True,  # noqa: E712
        )
        .order_by(Grade.gym_id, Grade.order, Grade.relative_difficulty)
        .all()
    ):
        grades_by_gym.setdefault(grade.gym_id, []).append(grade)

    boards_by_gym: dict[int, list[GymBoard]] = {}
    for board in (
        db.query(GymBoard)
        .filter(
            GymBoard.gym_id.in_(gym_ids),
            GymBoard.is_active == True,  # noqa: E712
        )
        .order_by(GymBoard.gym_id, GymBoard.id)
        .all()
    ):
        boards_by_gym.setdefault(board.gym_id, []).append(board)

    return [
        _gym_payload(g, grades_by_gym.get(g.id, []), boards_by_gym.get(g.id, []))
        for g in gyms
    ]


@router.post("", response_model=GymResponse, status_code=status.HTTP_201_CREATED)
def create_gym(
    gym_data: GymCreate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Create a new gym.
    """
    gym = Gym(**gym_data.model_dump())
    db.add(gym)
    db.flush()

    if gym.has_rope:
        seed_default_grades(db, gym, Discipline.ROPE)

    db.commit()
    db.refresh(gym)
    return gym


@router.get("/{gym_id}", response_model=GymWithGrades)
def get_gym(
    gym_id: int,
    discipline: Optional[str] = Query(
        None,
        description="boulder (default), rope, board or all",
    ),
    board_type: Optional[BoardType] = None,
    include_all_grades: bool = Query(
        False,
        description="Legacy flag equivalent to discipline=all",
    ),
    db: Session = Depends(get_db),
):
    """
    Get a specific gym with its grades and boards.

    By default only boulder grades are returned, so older clients keep seeing
    what they understand. Pass ``discipline=all`` (or the legacy
    ``include_all_grades=true``) to get every grade.
    """
    gym = db.query(Gym).filter(Gym.id == gym_id).first()

    if not gym:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Gym not found"
        )

    selected = None if include_all_grades else _parse_discipline(discipline)
    query = db.query(Grade).filter(Grade.gym_id == gym_id)
    if selected is not None:
        query = query.filter(Grade.discipline == selected)
    if board_type is not None:
        query = query.filter(Grade.board_type == board_type)
    grades = query.order_by(Grade.order, Grade.relative_difficulty).all()

    boards = db.query(GymBoard).filter(
        GymBoard.gym_id == gym_id
    ).order_by(GymBoard.id).all()

    return _gym_payload(gym, grades, boards)


@router.patch("/{gym_id}", response_model=GymResponse)
def update_gym(
    gym_id: int,
    gym_data: GymUpdate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Update a gym's information.

    Unverified gyms can be fixed by any authenticated user; verified ones are
    admin-only.
    """
    gym = db.query(Gym).filter(Gym.id == gym_id).first()
    
    if not gym:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Gym not found"
        )

    if not can_edit_gym(current_user, gym):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="This gym is verified: only admins can edit it",
        )
    
    update_data = gym_data.model_dump(exclude_unset=True)
    was_rope = bool(gym.has_rope)
    for field, value in update_data.items():
        setattr(gym, field, value)

    if was_rope and not gym.has_rope:
        # Turning rope off archives its scale so it disappears from pickers but
        # historical ascents keep their grade.
        db.query(Grade).filter(
            Grade.gym_id == gym.id,
            Grade.discipline == Discipline.ROPE,
        ).update({Grade.is_active: False}, synchronize_session=False)
    elif gym.has_rope and not was_rope:
        # Turning rope back on restores the scale and seeds any missing grade.
        db.query(Grade).filter(
            Grade.gym_id == gym.id,
            Grade.discipline == Discipline.ROPE,
        ).update({Grade.is_active: True}, synchronize_session=False)
        seed_default_grades(db, gym, Discipline.ROPE)

    db.commit()
    db.refresh(gym)
    
    return gym


@router.delete("/{gym_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_gym(
    gym_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Delete a gym (admin only).

    This cascades to the gym's sessions, ascents and competitions, so it is
    restricted to admins even for unverified gyms.
    """
    if not can_delete_gym(current_user):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Only admins can delete a gym",
        )

    gym = db.query(Gym).filter(Gym.id == gym_id).first()
    
    if not gym:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Gym not found"
        )
    
    db.delete(gym)
    db.commit()


@router.get("/{gym_id}/grades", response_model=List[GradeResponse])
def get_gym_grades(
    gym_id: int,
    discipline: Optional[str] = Query(
        None,
        description="boulder (default), rope, board or all",
    ),
    board_type: Optional[BoardType] = None,
    include_all_grades: bool = Query(
        False,
        description="Legacy flag equivalent to discipline=all",
    ),
    db: Session = Depends(get_db),
):
    """
    Get the grades of a gym, ordered by difficulty.

    Defaults to boulder grades for backwards compatibility. Use
    ``discipline=all`` to get every scale and ``board_type`` to pick one board.
    """
    gym = db.query(Gym).filter(Gym.id == gym_id).first()

    if not gym:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Gym not found"
        )

    selected = None if include_all_grades else _parse_discipline(discipline)
    query = db.query(Grade).filter(Grade.gym_id == gym_id)
    if selected is not None:
        query = query.filter(Grade.discipline == selected)
    if board_type is not None:
        query = query.filter(Grade.board_type == board_type)

    return query.order_by(Grade.order, Grade.relative_difficulty).all()


@router.get("/{gym_id}/boards", response_model=List[GymBoardResponse])
def list_gym_boards(gym_id: int, db: Session = Depends(get_db)):
    """List the boards installed at a gym (including archived ones)."""
    gym = db.query(Gym).filter(Gym.id == gym_id).first()
    if not gym:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Gym not found",
        )
    return (
        db.query(GymBoard)
        .filter(GymBoard.gym_id == gym_id)
        .order_by(GymBoard.id)
        .all()
    )


@router.post(
    "/{gym_id}/boards",
    response_model=GymBoardResponse,
    status_code=status.HTTP_201_CREATED,
)
def create_gym_board(
    gym_id: int,
    board_data: GymBoardCreate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    """
    Add a board to a gym and seed its default grade scale.

    If the gym already had that board archived, it is reactivated instead of
    creating a duplicate.
    """
    gym = db.query(Gym).filter(Gym.id == gym_id).first()
    if not gym:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Gym not found",
        )
    if not can_edit_gym(current_user, gym):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="This gym is verified: only admins can edit it",
        )

    existing = db.query(GymBoard).filter(
        GymBoard.gym_id == gym_id,
        GymBoard.board_type == board_data.board_type,
    ).first()

    grading = (
        board_data.grading_system
        or DEFAULT_BOARD_GRADING.get(board_data.board_type)
        or BoardGradingSystem.V_SCALE
    )

    if existing:
        existing.is_active = board_data.is_active
        existing.grading_system = grading
        board = existing
    else:
        board = GymBoard(
            gym_id=gym_id,
            board_type=board_data.board_type,
            grading_system=grading,
            is_active=board_data.is_active,
        )
        db.add(board)
        db.flush()

    if board.is_active:
        # Reactivating a board brings back the grades that were archived when
        # it was removed, so the scale is usable again.
        db.query(Grade).filter(
            Grade.gym_id == gym_id,
            Grade.discipline == Discipline.BOARD,
            Grade.board_type == board.board_type,
        ).update({Grade.is_active: True}, synchronize_session=False)
        seed_default_grades(
            db, gym, Discipline.BOARD, board.board_type, board.grading_system
        )

    db.commit()
    db.refresh(board)
    return board


@router.patch(
    "/{gym_id}/boards/{board_id}", response_model=GymBoardResponse
)
def update_gym_board(
    gym_id: int,
    board_id: int,
    board_data: GymBoardUpdate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    """Change a board's grading system or archive/restore it."""
    gym = db.query(Gym).filter(Gym.id == gym_id).first()
    if not gym:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Gym not found",
        )
    if not can_edit_gym(current_user, gym):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="This gym is verified: only admins can edit it",
        )

    board = db.query(GymBoard).filter(
        GymBoard.id == board_id,
        GymBoard.gym_id == gym_id,
    ).first()
    if not board:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Board not found",
        )

    for field, value in board_data.model_dump(exclude_unset=True).items():
        setattr(board, field, value)

    if board.is_active:
        db.query(Grade).filter(
            Grade.gym_id == gym_id,
            Grade.discipline == Discipline.BOARD,
            Grade.board_type == board.board_type,
        ).update({Grade.is_active: True}, synchronize_session=False)
        seed_default_grades(
            db, gym, Discipline.BOARD, board.board_type, board.grading_system
        )
    else:
        db.query(Grade).filter(
            Grade.gym_id == gym_id,
            Grade.discipline == Discipline.BOARD,
            Grade.board_type == board.board_type,
        ).update({Grade.is_active: False}, synchronize_session=False)

    db.commit()
    db.refresh(board)
    return board


@router.delete(
    "/{gym_id}/boards/{board_id}", status_code=status.HTTP_204_NO_CONTENT
)
def delete_gym_board(
    gym_id: int,
    board_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    """
    Remove a board from a gym.

    The board and its grades are archived (not deleted) so historical ascents
    keep their label and colour.
    """
    gym = db.query(Gym).filter(Gym.id == gym_id).first()
    if not gym:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Gym not found",
        )
    if not can_edit_gym(current_user, gym):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="This gym is verified: only admins can edit it",
        )

    board = db.query(GymBoard).filter(
        GymBoard.id == board_id,
        GymBoard.gym_id == gym_id,
    ).first()
    if not board:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Board not found",
        )

    board.is_active = False
    db.query(Grade).filter(
        Grade.gym_id == gym_id,
        Grade.discipline == Discipline.BOARD,
        Grade.board_type == board.board_type,
    ).update({Grade.is_active: False}, synchronize_session=False)

    db.commit()
    return None
