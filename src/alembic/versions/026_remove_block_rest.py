"""remove the timed rest between blocks

Revision ID: 026_remove_block_rest
Revises: 025_submax_grip_order
Create Date: 2026-12-08

The timer now pauses automatically when a block ends and waits for the user to
press play. The next block always starts with its 10-second preparation, so the
old rest_after_seconds countdown is no longer part of the execution.
"""

from alembic import op
import sqlalchemy as sa


revision = "026_remove_block_rest"
down_revision = "025_submax_grip_order"
branch_labels = None
depends_on = None


def upgrade() -> None:
    blocks = sa.table(
        "hangboard_workout_blocks",
        sa.column("rest_after_seconds", sa.Integer),
    )
    op.get_bind().execute(
        blocks.update().values(rest_after_seconds=0)
    )


def downgrade() -> None:
    # The old per-block rest values cannot be reconstructed reliably.
    pass
