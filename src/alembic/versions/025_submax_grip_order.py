"""reorder and rename the Sub-max diario grips

Revision ID: 025_submax_grip_order
Revises: 024_fix_submax_rest
Create Date: 2026-12-08

The routine follows the grip order: semiarqueo, extensión a 3 dedos, extensión
a 2 dedos, extensión con los otros 2 dedos, semiarqueo a 2 dedos y semiarqueo
con los otros 2 dedos. The initial seed used generic open/half-crimp/crimp
names.
"""

from alembic import op
import sqlalchemy as sa


revision = "025_submax_grip_order"
down_revision = "024_fix_submax_rest"
branch_labels = None
depends_on = None

WORKOUT_NAME = "Sub-max diario"

BLOCKS = [
    (
        "Semiarqueo",
        "Semiarqueo, hombros activos y pies en el suelo.",
        "semi_arch",
    ),
    (
        "Extensión 3 dedos",
        "Extensión con tres dedos; mantén la mano abierta y controlada.",
        "extension",
    ),
    (
        "Extensión 2 dedos",
        "Extensión con dos dedos; reduce la carga si es necesario.",
        "extension",
    ),
    (
        "Extensión otros 2 dedos",
        "Repite la extensión con la otra combinación de dos dedos.",
        "extension",
    ),
    (
        "Semiarqueo 2 dedos",
        "Semiarqueo con dos dedos; controla la carga.",
        "semi_arch",
    ),
    (
        "Semiarqueo otros 2 dedos",
        "Repite el semiarqueo con la otra combinación de dos dedos.",
        "semi_arch",
    ),
]

LEGACY_BLOCKS = [
    (
        "Hang abierto",
        "Agarre abierto, hombros activos y pies en el suelo.",
        "open",
    ),
    (
        "Semicrimp frontal",
        "Mantén el semicrimp sin descolgar los dedos.",
        "half_crimp",
    ),
    (
        "Crimp frontal",
        "Crimp controlado, sin dolor. Si molesta, cambia a semicrimp.",
        "full_crimp",
    ),
    (
        "Dos dedos frontal",
        "Dos dedos por mano; reduce carga si es necesario.",
        "two_finger",
    ),
    (
        "Semicrimp medio",
        "Repite el patrón con el agarre medio.",
        "half_crimp",
    ),
    (
        "Crimp medio",
        "Último bloque; prioriza técnica y control.",
        "full_crimp",
    ),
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
        sa.column("grip", sa.String),
    )
    for position, (name, notes, grip) in enumerate(values, start=1):
        conn.execute(
            blocks.update()
            .where(
                blocks.c.workout_id == workout_id,
                blocks.c.position == position,
            )
            .values(name=name, notes=notes, grip=grip)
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
    _apply(conn, workout_id, LEGACY_BLOCKS)
