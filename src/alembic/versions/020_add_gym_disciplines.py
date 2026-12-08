"""add gym boards, rope flag and climbing disciplines

Revision ID: 020_add_gym_disciplines
Revises: 019_add_refresh_tokens
Create Date: 2026-12-08

A gym can now list the LED boards it has (information only, no hardware
integration) and whether it has rope climbing. Grades and ascents gain a
discipline so a single session can mix boulders, rope routes and board
problems without mixing their scales:

- ``gyms.has_rope``: the gym has rope climbing.
- ``gym_boards``: board families installed at the gym.
- ``grades.discipline``: boulder | rope | board (existing rows -> boulder).
- ``grades.board_type``: board family for board grades.
- ``ascents.board_type`` / ``climb_name`` / ``angle``: hand-entered board
  problems (NULL for boulder and rope).
"""

from alembic import op
import sqlalchemy as sa


# revision identifiers, used by Alembic.
revision = "020_add_gym_disciplines"
down_revision = "019_add_refresh_tokens"
branch_labels = None
depends_on = None


DISCIPLINE = sa.Enum(
    "BOULDER", "ROPE", "BOARD", name="discipline"
)
BOARD_TYPE = sa.Enum(
    "KILTER", "MOONBOARD", "TENSION", "SHINY_WALL", "OTHER", name="boardtype"
)
BOARD_GRADING = sa.Enum(
    "V_SCALE", "FONT_SCALE", "CUSTOM", name="boardgradingsystem"
)


def upgrade() -> None:
    with op.batch_alter_table("gyms") as batch_op:
        batch_op.add_column(
            sa.Column(
                "has_rope",
                sa.Boolean(),
                nullable=False,
                server_default=sa.false(),
            )
        )

    op.create_table(
        "gym_boards",
        sa.Column("id", sa.Integer(), primary_key=True),
        sa.Column("gym_id", sa.Integer(), sa.ForeignKey("gyms.id"), nullable=False),
        sa.Column("board_type", BOARD_TYPE, nullable=False),
        sa.Column(
            "grading_system",
            BOARD_GRADING,
            nullable=False,
            server_default="V_SCALE",
        ),
        sa.Column(
            "is_active",
            sa.Boolean(),
            nullable=False,
            server_default=sa.true(),
        ),
        sa.Column("created_at", sa.DateTime(), nullable=True),
        sa.Column("updated_at", sa.DateTime(), nullable=True),
        sa.UniqueConstraint("gym_id", "board_type", name="uq_gym_boards_gym_type"),
    )
    op.create_index("ix_gym_boards_id", "gym_boards", ["id"])
    op.create_index("ix_gym_boards_gym_id", "gym_boards", ["gym_id"])
    op.create_index(
        "ix_gym_boards_is_active", "gym_boards", ["is_active"]
    )

    with op.batch_alter_table("grades") as batch_op:
        batch_op.add_column(
            sa.Column(
                "discipline",
                DISCIPLINE,
                nullable=False,
                server_default="BOULDER",
            )
        )
        batch_op.add_column(
            sa.Column("board_type", BOARD_TYPE, nullable=True)
        )
        batch_op.create_index("ix_grades_discipline", ["discipline"])
        batch_op.create_index("ix_grades_board_type", ["board_type"])

    with op.batch_alter_table("ascents") as batch_op:
        batch_op.add_column(
            sa.Column("board_type", BOARD_TYPE, nullable=True)
        )
        batch_op.add_column(
            sa.Column("climb_name", sa.String(length=200), nullable=True)
        )
        batch_op.add_column(sa.Column("angle", sa.Integer(), nullable=True))
        batch_op.create_index("ix_ascents_board_type", ["board_type"])


def downgrade() -> None:
    with op.batch_alter_table("ascents") as batch_op:
        batch_op.drop_index("ix_ascents_board_type")
        batch_op.drop_column("angle")
        batch_op.drop_column("climb_name")
        batch_op.drop_column("board_type")

    with op.batch_alter_table("grades") as batch_op:
        batch_op.drop_index("ix_grades_board_type")
        batch_op.drop_index("ix_grades_discipline")
        batch_op.drop_column("board_type")
        batch_op.drop_column("discipline")

    op.drop_index("ix_gym_boards_is_active", table_name="gym_boards")
    op.drop_index("ix_gym_boards_gym_id", table_name="gym_boards")
    op.drop_index("ix_gym_boards_id", table_name="gym_boards")
    op.drop_table("gym_boards")

    with op.batch_alter_table("gyms") as batch_op:
        batch_op.drop_column("has_rope")
