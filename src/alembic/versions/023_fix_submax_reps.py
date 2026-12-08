"""fix reps in the Sub-max diario system template

Revision ID: 023_fix_submax_reps
Revises: 022_add_hangboard_workouts
Create Date: 2026-12-08

The generic Sub-max daily routine uses 1x6 for the first two grips and 1x2 for
the remaining four. The initial seed used 6 repetitions everywhere.
"""

from alembic import op
import sqlalchemy as sa


revision = "023_fix_submax_reps"
down_revision = "022_add_hangboard_workouts"
branch_labels = None
depends_on = None

WORKOUT_NAME = "Sub-max diario"


def _workout_id(conn):
    workouts = sa.table(
        "hangboard_workouts",
        sa.column("id", sa.Integer),
        sa.column("name", sa.String),
        sa.column("is_system", sa.Boolean),
    )
    row = conn.execute(
        sa.select(workouts.c.id).where(
            workouts.c.name == WORKOUT_NAME,
            workouts.c.is_system.is_(True),
        )
    ).first()
    return row.id if row else None


def upgrade() -> None:
    conn = op.get_bind()
    workout_id = _workout_id(conn)
    if workout_id is None:
        return
    blocks = sa.table(
        "hangboard_workout_blocks",
        sa.column("workout_id", sa.Integer),
        sa.column("position", sa.Integer),
        sa.column("reps", sa.Integer),
    )
    conn.execute(
        blocks.update()
        .where(
            blocks.c.workout_id == workout_id,
            blocks.c.position >= 3,
        )
        .values(reps=2)
    )


def downgrade() -> None:
    conn = op.get_bind()
    workout_id = _workout_id(conn)
    if workout_id is None:
        return
    blocks = sa.table(
        "hangboard_workout_blocks",
        sa.column("workout_id", sa.Integer),
        sa.column("position", sa.Integer),
        sa.column("reps", sa.Integer),
    )
    conn.execute(
        blocks.update()
        .where(
            blocks.c.workout_id == workout_id,
            blocks.c.position >= 3,
        )
        .values(reps=6)
    )
