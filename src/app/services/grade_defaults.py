"""
Default grade scales for the new disciplines.

When a gym adds a board or turns on rope climbing, Chalkin seeds a sensible
scale so the user can start logging immediately. Every seeded grade is a
normal row: it can be renamed, reordered or archived afterwards.
"""
from typing import List, Optional, Tuple

from sqlalchemy.orm import Session

from app.models.board import BoardGradingSystem, BoardType, Discipline
from app.models.grade import Grade
from app.models.gym import Gym

# (label, relative_difficulty)
V_SCALE: List[Tuple[str, float]] = [
    ("VB", 0.5),
    *[(f"V{i}", float(i + 1)) for i in range(13)],
]

FONT_SCALE: List[Tuple[str, float]] = [
    ("4", 1.0),
    ("4+", 1.5),
    ("5", 2.0),
    ("5+", 2.5),
    ("6A", 3.0),
    ("6A+", 3.5),
    ("6B", 4.0),
    ("6B+", 4.5),
    ("6C", 5.0),
    ("6C+", 5.5),
    ("7A", 6.0),
    ("7A+", 6.5),
    ("7B", 7.0),
    ("7B+", 7.5),
    ("7C", 8.0),
    ("7C+", 8.5),
    ("8A", 9.0),
    ("8A+", 9.5),
    ("8B", 10.0),
    ("8B+", 10.5),
    ("8C", 11.0),
    ("8C+", 11.5),
]

FRENCH_SCALE: List[Tuple[str, float]] = [
    (label, index * 0.5)
    for index, label in enumerate(
        [
            "4a", "4a+", "4b", "4b+", "4c", "4c+",
            "5a", "5a+", "5b", "5b+", "5c", "5c+",
            "6a", "6a+", "6b", "6b+", "6c", "6c+",
            "7a", "7a+", "7b", "7b+", "7c", "7c+",
            "8a", "8a+", "8b", "8b+", "8c", "8c+",
            "9a",
        ]
    )
]

# Colours for the automatically seeded rope/board scales. The order goes from
# easy (green) to hard (black/grey), so a board or rope scale is readable at a
# glance without forcing the gym to pick a colour for every grade.
GRADE_PALETTE: List[str] = [
    "#22C55E", "#10B981", "#84CC16", "#65A30D",
    "#EAB308", "#FACC15", "#F59E0B", "#F97316",
    "#FB923C", "#EF4444", "#DC2626", "#B91C1C",
    "#C026D3", "#A855F7", "#7C3AED", "#1F2937",
]


def color_for_difficulty(relative_difficulty: float) -> str:
    """Deterministic colour for a grade, based on its relative difficulty."""
    index = int(round(relative_difficulty or 0))
    return GRADE_PALETTE[max(0, min(index, len(GRADE_PALETTE) - 1))]



def scale_for(
    discipline: Discipline,
    board_type: Optional[BoardType],
    grading_system: Optional[BoardGradingSystem] = None,
) -> List[Tuple[str, float]]:
    """Return the default scale for a discipline/board."""
    if discipline == Discipline.ROPE:
        return FRENCH_SCALE
    if discipline == Discipline.BOARD:
        if grading_system == BoardGradingSystem.FONT_SCALE:
            return FONT_SCALE
        if grading_system == BoardGradingSystem.V_SCALE:
            return V_SCALE
        # Custom starts from the board family default.
        if board_type in (BoardType.MOONBOARD, BoardType.SHINY_WALL):
            return FONT_SCALE
        return V_SCALE
    return []


def seed_default_grades(
    db: Session,
    gym: Gym,
    discipline: Discipline,
    board_type: Optional[BoardType] = None,
    grading_system: Optional[BoardGradingSystem] = None,
) -> int:
    """Create the missing default grades for a scope. Returns how many.

    Existing labels are left untouched, so this is safe to call repeatedly and
    never overwrites a scale the gym has customised.
    """
    scale = scale_for(discipline, board_type, grading_system)
    if not scale:
        return 0

    existing = {
        (grade.label or "").strip().casefold()
        for grade in db.query(Grade).filter(Grade.gym_id == gym.id).all()
        if (grade.discipline or Discipline.BOULDER) == discipline
        and grade.board_type == board_type
    }

    created = 0
    base_order = len(existing)
    for index, (label, difficulty) in enumerate(scale):
        if label.casefold() in existing:
            continue
        db.add(
            Grade(
                gym_id=gym.id,
                label=label,
                color_hex=GRADE_PALETTE[index % len(GRADE_PALETTE)],
                relative_difficulty=min(difficulty, 15),
                order=base_order + index,
                discipline=discipline,
                board_type=board_type,
                is_active=True,
            )
        )
        created += 1

    if created:
        db.flush()
    return created
