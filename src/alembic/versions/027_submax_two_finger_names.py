"""rename the two-finger blocks of the Sub-max diario template

Revision ID: 027_submax_two_finger_names
Revises: 026_remove_block_rest
Create Date: 2026-12-08

The two-finger grips are index-middle and middle-ring. The old generic names
("Extensión 2 dedos", "otros 2 dedos") did not say which fingers to use.
"""

from alembic import op
import sqlalchemy as sa


revision = "027_submax_two_finger_names"
down_revision = "026_remove_block_rest"
branch_labels = None
depends_on = None

WORKOUT_NAME = "Sub-max diario"

BLOCKS = [
    (
        "Extensión índice-medio",
        "Extensión con índice y medio; reduce la carga si es necesario.",
    ),
    (
        "Extensión medio-anular",
        "Extensión con medio y anular; controla la carga.",
    ),
    (
        "Semiarqueo índice-medio",
        "Semiarqueo con índice y medio; controla la carga.",
    ),
    (
        "Semiarqueo medio-anular",
        "Semiarqueo con medio y anular; controla la carga.",
    ),
]

PREVIOUS = [
    ("Extensión 2 dedos", "Extensión con dos dedos; reduce la carga si es necesario."),
    ("Extensión otros 2 dedos", "Repite la extensión con la otra combinación de dos dedos."),
    ("Semiarqueo 2 dedos", "Semiarqueo con dos dedos; controla la carga."),
    ("Semiarqueo otros 2 dedos", "Repite el semiarqueo con la otra combinación de dos dedos."),
]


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


def _apply(conn, workout_id, values):
    blocks = sa.table(
        "hangboard_workout_blocks",
        sa.column("workout_id", sa.Integer),
        sa.column("position", sa.Integer),
        sa.column("name", sa.String),
        sa.column("notes", sa.Text),
    )
    for position, (name, notes) in enumerate(values, start=3):
        conn.execute(
            blocks.update()
            .where(
                blocks.c.workout_id == workout_id,
                blocks.c.position == position,
            )
            .values(name=name, notes=notes)
        )


def upgrade() -> None:
    conn = op.get_bind()
    workout_id = _workout_id(conn)
    if workout_id is None:
        return
    _apply(conn, workout_id, BLOCKS)


def downgrade() -> None:
    conn = op.get_bind()
    workout_id = _workout_id(conn)
    if workout_id is None:
        return
    _apply(conn, workout_id, PREVIOUS)
