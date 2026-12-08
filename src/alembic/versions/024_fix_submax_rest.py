"""remove extra block rests from the Sub-max diario template

Revision ID: 024_fix_submax_rest
Revises: 023_fix_submax_reps
Create Date: 2026-12-08

The routine's 8 minutes are 3m20s of work plus 4m40s of rest between reps.
There is no additional rest between blocks; the original seed added 150s after
each block and inflated the estimate to 21 minutes.
"""

from alembic import op
import sqlalchemy as sa


revision = "024_fix_submax_rest"
down_revision = "023_fix_submax_reps"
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
        sa.column("rest_after_seconds", sa.Integer),
    )
    conn.execute(
        blocks.update()
        .where(blocks.c.workout_id == workout_id)
        .values(rest_after_seconds=0)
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
        sa.column("rest_after_seconds", sa.Integer),
    )
    conn.execute(
        blocks.update()
        .where(
            blocks.c.workout_id == workout_id,
            blocks.c.position < 6,
        )
        .values(rest_after_seconds=150)
    )
