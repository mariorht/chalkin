"""add hangboard workout templates and workout execution fields

Revision ID: 022_add_hangboard_workouts
Revises: 021_add_grade_colors
Create Date: 2026-12-08

A hangboard workout is a reusable routine with ordered blocks. Each block has
its own sets, reps, work and rest timings. When a user runs a workout, the
completed blocks are stored as normal session exercises with a link back to the
template and a snapshot of the workout name.
"""

from alembic import op
import sqlalchemy as sa


revision = "022_add_hangboard_workouts"
down_revision = "021_add_grade_colors"
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.create_table(
        "hangboard_workouts",
        sa.Column("id", sa.Integer(), primary_key=True),
        sa.Column(
            "owner_id",
            sa.Integer(),
            sa.ForeignKey("users.id", ondelete="CASCADE"),
            nullable=True,
        ),
        sa.Column("name", sa.String(length=120), nullable=False),
        sa.Column("description", sa.Text(), nullable=True),
        sa.Column(
            "prep_seconds",
            sa.Integer(),
            nullable=False,
            server_default="10",
        ),
        sa.Column(
            "is_system",
            sa.Boolean(),
            nullable=False,
            server_default=sa.false(),
        ),
        sa.Column(
            "is_archived",
            sa.Boolean(),
            nullable=False,
            server_default=sa.false(),
        ),
        sa.Column(
            "source_workout_id",
            sa.Integer(),
            sa.ForeignKey("hangboard_workouts.id", ondelete="SET NULL"),
            nullable=True,
        ),
        sa.Column("created_at", sa.DateTime(), nullable=True),
        sa.Column("updated_at", sa.DateTime(), nullable=True),
    )
    op.create_index("ix_hangboard_workouts_id", "hangboard_workouts", ["id"])
    op.create_index(
        "ix_hangboard_workouts_owner_id", "hangboard_workouts", ["owner_id"]
    )
    op.create_index(
        "ix_hangboard_workouts_is_system",
        "hangboard_workouts",
        ["is_system"],
    )
    op.create_index(
        "ix_hangboard_workouts_is_archived",
        "hangboard_workouts",
        ["is_archived"],
    )

    op.create_table(
        "hangboard_workout_blocks",
        sa.Column("id", sa.Integer(), primary_key=True),
        sa.Column(
            "workout_id",
            sa.Integer(),
            sa.ForeignKey("hangboard_workouts.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column(
            "position",
            sa.Integer(),
            nullable=False,
            server_default="1",
        ),
        sa.Column("name", sa.String(length=120), nullable=False),
        sa.Column(
            "exercise_type",
            sa.String(length=50),
            nullable=False,
            server_default="fingerboard",
        ),
        sa.Column("notes", sa.Text(), nullable=True),
        sa.Column("edge_depth_mm", sa.Integer(), nullable=True),
        sa.Column("hand", sa.String(length=10), nullable=True),
        sa.Column("grip", sa.String(length=30), nullable=True),
        sa.Column("added_weight_kg", sa.Float(), nullable=True),
        sa.Column("body_weight_kg", sa.Float(), nullable=True),
        sa.Column("sets", sa.Integer(), nullable=False, server_default="1"),
        sa.Column("reps", sa.Integer(), nullable=False, server_default="1"),
        sa.Column(
            "work_seconds",
            sa.Integer(),
            nullable=False,
            server_default="10",
        ),
        sa.Column(
            "rest_seconds",
            sa.Integer(),
            nullable=False,
            server_default="20",
        ),
        sa.Column(
            "set_rest_seconds",
            sa.Integer(),
            nullable=False,
            server_default="0",
        ),
        sa.Column(
            "rest_after_seconds",
            sa.Integer(),
            nullable=False,
            server_default="0",
        ),
        sa.Column("media_url", sa.String(length=500), nullable=True),
        sa.Column("created_at", sa.DateTime(), nullable=True),
        sa.Column("updated_at", sa.DateTime(), nullable=True),
    )
    op.create_index(
        "ix_hangboard_workout_blocks_id",
        "hangboard_workout_blocks",
        ["id"],
    )
    op.create_index(
        "ix_hangboard_workout_blocks_workout_id",
        "hangboard_workout_blocks",
        ["workout_id"],
    )

    with op.batch_alter_table("session_exercises") as batch_op:
        batch_op.add_column(
            sa.Column("workout_id", sa.Integer(), nullable=True)
        )
        batch_op.add_column(
            sa.Column("workout_block_id", sa.Integer(), nullable=True)
        )
        batch_op.add_column(
            sa.Column("workout_name", sa.String(length=120), nullable=True)
        )
        batch_op.add_column(sa.Column("completed_sets", sa.Integer(), nullable=True))
        batch_op.add_column(sa.Column("completed_reps", sa.Integer(), nullable=True))
        batch_op.add_column(
            sa.Column("actual_work_seconds", sa.Integer(), nullable=True)
        )
        batch_op.create_foreign_key(
            "fk_session_exercises_workout_id",
            "hangboard_workouts",
            ["workout_id"],
            ["id"],
            ondelete="SET NULL",
        )
        batch_op.create_foreign_key(
            "fk_session_exercises_workout_block_id",
            "hangboard_workout_blocks",
            ["workout_block_id"],
            ["id"],
            ondelete="SET NULL",
        )
        batch_op.create_index(
            "ix_session_exercises_workout_id", ["workout_id"]
        )
        batch_op.create_index(
            "ix_session_exercises_workout_block_id", ["workout_block_id"]
        )


def downgrade() -> None:
    with op.batch_alter_table("session_exercises") as batch_op:
        batch_op.drop_index("ix_session_exercises_workout_block_id")
        batch_op.drop_index("ix_session_exercises_workout_id")
        batch_op.drop_constraint(
            "fk_session_exercises_workout_block_id", type_="foreignkey"
        )
        batch_op.drop_constraint(
            "fk_session_exercises_workout_id", type_="foreignkey"
        )
        batch_op.drop_column("actual_work_seconds")
        batch_op.drop_column("completed_reps")
        batch_op.drop_column("completed_sets")
        batch_op.drop_column("workout_name")
        batch_op.drop_column("workout_block_id")
        batch_op.drop_column("workout_id")

    op.drop_index(
        "ix_hangboard_workout_blocks_workout_id",
        table_name="hangboard_workout_blocks",
    )
    op.drop_index(
        "ix_hangboard_workout_blocks_id",
        table_name="hangboard_workout_blocks",
    )
    op.drop_table("hangboard_workout_blocks")

    op.drop_index(
        "ix_hangboard_workouts_is_archived",
        table_name="hangboard_workouts",
    )
    op.drop_index(
        "ix_hangboard_workouts_is_system",
        table_name="hangboard_workouts",
    )
    op.drop_index(
        "ix_hangboard_workouts_owner_id",
        table_name="hangboard_workouts",
    )
    op.drop_index("ix_hangboard_workouts_id", table_name="hangboard_workouts")
    op.drop_table("hangboard_workouts")
