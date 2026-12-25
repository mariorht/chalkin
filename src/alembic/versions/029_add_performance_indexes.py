"""add missing performance indexes across core tables

Revision ID: 029_add_performance_indexes
Revises: 028_add_user_achievements
Create Date: 2026-12-25
"""

from alembic import op


revision = "029_add_performance_indexes"
down_revision = "028_add_user_achievements"
branch_labels = None
depends_on = None


INDEXES = (
    ("ix_grades_gym_id", "grades", "gym_id"),
    ("ix_sessions_gym_date_ended", "sessions", "gym_id, date, ended_at"),
    ("ix_ascents_grade_status", "ascents", "grade_id, status"),
    ("ix_friendships_friend_status", "friendships", "friend_id, status"),
    ("ix_competitions_dates_status", "competitions", "start_date, end_date, status"),
    ("ix_invitations_created_by", "invitations", "created_by_user_id"),
)


def upgrade() -> None:
    for name, table, cols in INDEXES:
        op.execute(f"CREATE INDEX IF NOT EXISTS {name} ON {table} ({cols})")


def downgrade() -> None:
    for name, _table, _cols in reversed(INDEXES):
        op.execute(f"DROP INDEX IF EXISTS {name}")
