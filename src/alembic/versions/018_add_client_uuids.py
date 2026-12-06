"""add client_uuid idempotency keys

Revision ID: 018_add_client_uuids
Revises: 017_add_grade_active
Create Date: 2026-12-06

Offline-first clients create entities locally and sync them later. The
``client_uuid`` is generated on the device and lets the API identify retries
without creating duplicates. Rows created from the web keep it NULL.
"""

from alembic import op
import sqlalchemy as sa

# revision identifiers, used by Alembic.
revision = '018_add_client_uuids'
down_revision = '017_add_grade_active'
branch_labels = None
depends_on = None


_TABLES = (
    # table, unique constraint name, parent columns for the uniqueness
    ("sessions", "uq_sessions_user_client_uuid", ["user_id", "client_uuid"]),
    ("ascents", "uq_ascents_session_client_uuid", ["session_id", "client_uuid"]),
    (
        "session_exercises",
        "uq_exercises_session_client_uuid",
        ["session_id", "client_uuid"],
    ),
    (
        "sense_reps",
        "uq_sense_reps_exercise_client_uuid",
        ["exercise_id", "client_uuid"],
    ),
)


def upgrade() -> None:
    for table, constraint, columns in _TABLES:
        with op.batch_alter_table(table) as batch_op:
            batch_op.add_column(
                sa.Column("client_uuid", sa.String(length=36), nullable=True)
            )
            batch_op.create_index(f"ix_{table}_client_uuid", ["client_uuid"])
            batch_op.create_unique_constraint(constraint, columns)


def downgrade() -> None:
    for table, constraint, _columns in reversed(_TABLES):
        with op.batch_alter_table(table) as batch_op:
            batch_op.drop_constraint(constraint, type_="unique")
            batch_op.drop_index(f"ix_{table}_client_uuid")
            batch_op.drop_column("client_uuid")
