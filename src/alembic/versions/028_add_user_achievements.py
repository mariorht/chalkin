"""add user_achievements table and backfill existing users

Revision ID: 028_add_user_achievements
Revises: 027_submax_two_finger_names
Create Date: 2026-12-23
"""

from alembic import op
import sqlalchemy as sa
from sqlalchemy.orm import Session


revision = "028_add_user_achievements"
down_revision = "027_submax_two_finger_names"
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.create_table(
        "user_achievements",
        sa.Column("id", sa.Integer(), primary_key=True, nullable=False),
        sa.Column(
            "user_id",
            sa.Integer(),
            sa.ForeignKey("users.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column("achievement_key", sa.String(length=64), nullable=False),
        sa.Column("tier", sa.Integer(), nullable=False, server_default="1"),
        sa.Column("unlocked_at", sa.DateTime(), nullable=False),
        sa.Column("seen_at", sa.DateTime(), nullable=True),
        sa.UniqueConstraint(
            "user_id",
            "achievement_key",
            "tier",
            name="uq_user_achievements_user_key_tier",
        ),
    )
    op.create_index(
        "ix_user_achievements_user_id",
        "user_achievements",
        ["user_id"],
        unique=False,
    )
    op.create_index(
        "ix_user_achievements_achievement_key",
        "user_achievements",
        ["achievement_key"],
        unique=False,
    )
    op.create_index(
        "ix_user_achievements_seen_at",
        "user_achievements",
        ["seen_at"],
        unique=False,
    )

    # Backfill achievements retroactively for all existing users.
    # Rows are inserted with seen_at=NULL so each user sees a celebration
    # summary the next time they open the web app or Android app.
    bind = op.get_bind()
    session = Session(bind=bind)
    try:
        from app.services.achievements import backfill_all_users

        backfill_all_users(session, mark_seen=False)
    finally:
        session.close()


def downgrade() -> None:
    op.drop_index("ix_user_achievements_seen_at", table_name="user_achievements")
    op.drop_index("ix_user_achievements_achievement_key", table_name="user_achievements")
    op.drop_index("ix_user_achievements_user_id", table_name="user_achievements")
    op.drop_table("user_achievements")
