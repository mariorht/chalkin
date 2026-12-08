"""
Shared validation for grades and ascents across disciplines.

A grade tells which kind of climbing an ascent belongs to:

- ``boulder``: normal gym boulder (colour/V/Font scale). Only these can be
  tagged for a league.
- ``rope``: rope route, recorded with a French grade and a status.
- ``board``: hand-entered problem on an LED board; it needs a board family,
  a problem name and can carry a wall angle.

Boulder and rope ascents never store board fields. Board ascents always do.
"""
from typing import Optional

from fastapi import HTTPException, status

from app.models.board import BoardType, Discipline
from app.models.grade import Grade


def validate_grade_scope(
    discipline: Discipline, board_type: Optional[BoardType]
) -> None:
    """Ensure a grade's discipline and board family are consistent."""
    if discipline == Discipline.BOARD and board_type is None:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Los grados de placa necesitan un tipo de placa",
        )
    if discipline != Discipline.BOARD and board_type is not None:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Solo los grados de placa pueden tener tipo de placa",
        )


def normalize_ascent_scope(
    grade: Grade,
    *,
    board_type: Optional[BoardType] = None,
    climb_name: Optional[str] = None,
    angle: Optional[int] = None,
    competition_id: Optional[int] = None,
) -> dict:
    """Validate and normalize the discipline-specific fields of an ascent.

    Returns the values that must be stored for ``board_type``, ``climb_name``
    and ``angle``. Raises ``HTTPException`` when the combination is invalid.
    """
    discipline = grade.discipline or Discipline.BOULDER

    if competition_id is not None and discipline != Discipline.BOULDER:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Solo los bloques del gimnasio pueden puntuar en una liga",
        )

    if discipline != Discipline.BOARD:
        # Rope routes are recorded with grade and status only; boulders keep
        # their existing behaviour. Board fields are cleared so a grade change
        # cannot leave stale data behind.
        return {"board_type": None, "climb_name": None, "angle": None}

    family = board_type or grade.board_type
    if family is None:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="El grado de placa no tiene tipo de placa",
        )
    if grade.board_type is not None and family != grade.board_type:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="El grado pertenece a otra placa",
        )

    name = (climb_name or "").strip()
    if not name:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="El nombre del bloque de placa es obligatorio",
        )

    return {"board_type": family, "climb_name": name, "angle": angle}
