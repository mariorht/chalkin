"""add default colours to rope and board grades

Revision ID: 021_add_grade_colors
Revises: 020_add_gym_disciplines
Create Date: 2026-12-08

The first seeds of the rope and board scales had no colour, so every grade dot
looked the same. This backfills a deterministic colour based on relative
difficulty for existing rope/board grades. New seeds already carry colours.
"""

from alembic import op
import sqlalchemy as sa


revision = "021_add_grade_colors"
down_revision = "020_add_gym_disciplines"
branch_labels = None
depends_on = None


GRADE_PALETTE = [
    "#22C55E", "#10B981", "#84CC16", "#65A30D",
    "#EAB308", "#FACC15", "#F59E0B", "#F97316",
    "#FB923C", "#EF4444", "#DC2626", "#B91C1C",
    "#C026D3", "#A855F7", "#7C3AED", "#1F2937",
]


def upgrade() -> None:
    conn = op.get_bind()
    grades = sa.table(
        "grades",
        sa.column("id", sa.Integer),
        sa.column("color_hex", sa.String),
        sa.column("relative_difficulty", sa.Float),
        sa.column("discipline", sa.String),
    )
    rows = conn.execute(
        sa.select(
            grades.c.id,
            grades.c.relative_difficulty,
            grades.c.discipline,
            grades.c.color_hex,
        ).where(
            sa.or_(
                grades.c.color_hex.is_(None),
                # Early saves through the web colour picker turned the missing
                # colour into black. Rope/board black is not a real default.
                sa.func.lower(grades.c.color_hex) == "#000000",
            )
        )
    ).all()

    for grade_id, difficulty, discipline, _color in rows:
        if discipline not in ("ROPE", "BOARD"):
            continue
        index = int(round(difficulty or 0))
        index = max(0, min(index, len(GRADE_PALETTE) - 1))
        conn.execute(
            grades.update()
            .where(grades.c.id == grade_id)
            .values(color_hex=GRADE_PALETTE[index])
        )


def downgrade() -> None:
    # Colours are not destructive; keep them on downgrade.
    pass
