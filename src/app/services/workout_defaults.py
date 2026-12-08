"""
Chalkin's generic hangboard routines.

These are system templates: every user sees them, nobody edits them directly.
Duplicating one creates a personal, fully editable copy. The protocols are
generic training patterns (max hangs, repeaters, density hangs...) and do not
reproduce any third-party routine text or media.
"""
from typing import Dict, List

from sqlalchemy.orm import Session

from app.models.workout import HangboardWorkout, HangboardWorkoutBlock


SYSTEM_WORKOUTS: List[Dict] = [
    {
        "name": "Calentamiento de fingerboard",
        "description": (
            "Rutina suave para activar dedos y antebrazos antes de una sesión "
            "de bloque o de un entrenamiento más intenso."
        ),
        "prep_seconds": 10,
        "blocks": [
            {
                "name": "Hangs suaves",
                "exercise_type": "fingerboard",
                "notes": "Sin lastre. Busca activación, no intensidad.",
                "edge_depth_mm": 20,
                "hand": "both",
                "grip": "open",
                "sets": 2,
                "reps": 5,
                "work_seconds": 10,
                "rest_seconds": 20,
                "set_rest_seconds": 60,
                "rest_after_seconds": 60,
            },
            {
                "name": "Semicrimp suave",
                "exercise_type": "fingerboard",
                "notes": "Mantén los hombros activos y el cuerpo relajado.",
                "edge_depth_mm": 18,
                "hand": "both",
                "grip": "half_crimp",
                "sets": 1,
                "reps": 5,
                "work_seconds": 7,
                "rest_seconds": 20,
                "set_rest_seconds": 0,
                "rest_after_seconds": 0,
            },
        ],
    },
    {
        "name": "Max hangs",
        "description": (
            "Bloques de fuerza máxima con descansos largos. Añade lastre de "
            "forma progresiva y baja la carga si no puedes mantener la posición."
        ),
        "prep_seconds": 10,
        "blocks": [
            {
                "name": "Max hang",
                "exercise_type": "fingerboard",
                "notes": "10 segundos de calidad; si pierdes la posición, para.",
                "edge_depth_mm": 20,
                "hand": "both",
                "grip": "half_crimp",
                "sets": 5,
                "reps": 1,
                "work_seconds": 10,
                "rest_seconds": 0,
                "set_rest_seconds": 180,
                "rest_after_seconds": 0,
            },
        ],
    },
    {
        "name": "Repeaters 7:3",
        "description": (
            "Protocolo clásico de repeticiones: 7 segundos de trabajo y 3 de "
            "descanso. Descansos largos entre series."
        ),
        "prep_seconds": 10,
        "blocks": [
            {
                "name": "Repeaters 7:3",
                "exercise_type": "fingerboard",
                "notes": "Mantén el mismo agarre durante toda la serie.",
                "edge_depth_mm": 20,
                "hand": "both",
                "grip": "half_crimp",
                "sets": 3,
                "reps": 6,
                "work_seconds": 7,
                "rest_seconds": 3,
                "set_rest_seconds": 180,
                "rest_after_seconds": 0,
            },
        ],
    },
    {
        "name": "Repeaters 10:5",
        "description": (
            "Variante de repeaters con más tiempo bajo tensión y descanso "
            "proporcionalmente mayor entre repeticiones."
        ),
        "prep_seconds": 10,
        "blocks": [
            {
                "name": "Repeaters 10:5",
                "exercise_type": "fingerboard",
                "notes": "Ajusta el lastre para poder completar todas las reps.",
                "edge_depth_mm": 20,
                "hand": "both",
                "grip": "half_crimp",
                "sets": 3,
                "reps": 6,
                "work_seconds": 10,
                "rest_seconds": 5,
                "set_rest_seconds": 180,
                "rest_after_seconds": 0,
            },
        ],
    },
    {
        "name": "Density hangs",
        "description": (
            "Hangs largos con descansos moderados para acumular tiempo bajo "
            "tensión con una carga que puedas controlar."
        ),
        "prep_seconds": 10,
        "blocks": [
            {
                "name": "Density hang",
                "exercise_type": "fingerboard",
                "notes": "30 segundos por repetición. No busques el fallo.",
                "edge_depth_mm": 20,
                "hand": "both",
                "grip": "half_crimp",
                "sets": 4,
                "reps": 1,
                "work_seconds": 30,
                "rest_seconds": 0,
                "set_rest_seconds": 120,
                "rest_after_seconds": 0,
            },
        ],
    },
    {
        "name": "Sub-max diario",
        "description": (
            "Rutina de volumen sub-máximo con varios agarres. Pensada para "
            "hacer varios días por semana sin llegar al fallo."
        ),
        "prep_seconds": 10,
        "blocks": [
            {
                "name": "Semiarqueo",
                "exercise_type": "fingerboard",
                "notes": "Semiarqueo, hombros activos y pies en el suelo.",
                "edge_depth_mm": 20,
                "hand": "both",
                "grip": "semi_arch",
                "sets": 1,
                "reps": 6,
                "work_seconds": 10,
                "rest_seconds": 20,
                "set_rest_seconds": 0,
                "rest_after_seconds": 0,
            },
            {
                "name": "Extensión 3 dedos",
                "exercise_type": "fingerboard",
                "notes": "Extensión con tres dedos; mantén la mano abierta y controlada.",
                "edge_depth_mm": 20,
                "hand": "both",
                "grip": "extension",
                "sets": 1,
                "reps": 6,
                "work_seconds": 10,
                "rest_seconds": 20,
                "set_rest_seconds": 0,
                "rest_after_seconds": 0,
            },
            {
                "name": "Extensión 2 dedos",
                "exercise_type": "fingerboard",
                "notes": "Extensión con dos dedos; reduce la carga si es necesario.",
                "edge_depth_mm": 20,
                "hand": "both",
                "grip": "extension",
                "sets": 1,
                "reps": 2,
                "work_seconds": 10,
                "rest_seconds": 20,
                "set_rest_seconds": 0,
                "rest_after_seconds": 0,
            },
            {
                "name": "Extensión otros 2 dedos",
                "exercise_type": "fingerboard",
                "notes": "Repite la extensión con la otra combinación de dos dedos.",
                "edge_depth_mm": 20,
                "hand": "both",
                "grip": "extension",
                "sets": 1,
                "reps": 2,
                "work_seconds": 10,
                "rest_seconds": 20,
                "set_rest_seconds": 0,
                "rest_after_seconds": 0,
            },
            {
                "name": "Semiarqueo 2 dedos",
                "exercise_type": "fingerboard",
                "notes": "Semiarqueo con dos dedos; controla la carga.",
                "edge_depth_mm": 20,
                "hand": "both",
                "grip": "semi_arch",
                "sets": 1,
                "reps": 2,
                "work_seconds": 10,
                "rest_seconds": 20,
                "set_rest_seconds": 0,
                "rest_after_seconds": 0,
            },
            {
                "name": "Semiarqueo otros 2 dedos",
                "exercise_type": "fingerboard",
                "notes": "Repite el semiarqueo con la otra combinación de dos dedos.",
                "edge_depth_mm": 20,
                "hand": "both",
                "grip": "semi_arch",
                "sets": 1,
                "reps": 2,
                "work_seconds": 10,
                "rest_seconds": 20,
                "set_rest_seconds": 0,
                "rest_after_seconds": 0,
            },
        ],
    },
]


def _block_row(block: Dict, position: int) -> HangboardWorkoutBlock:
    return HangboardWorkoutBlock(
        position=position,
        name=block["name"],
        exercise_type=block.get("exercise_type", "fingerboard"),
        notes=block.get("notes"),
        edge_depth_mm=block.get("edge_depth_mm"),
        hand=block.get("hand"),
        grip=block.get("grip"),
        added_weight_kg=block.get("added_weight_kg"),
        body_weight_kg=block.get("body_weight_kg"),
        sets=block.get("sets", 1),
        reps=block.get("reps", 1),
        work_seconds=block.get("work_seconds", 10),
        rest_seconds=block.get("rest_seconds", 0),
        set_rest_seconds=block.get("set_rest_seconds", 0),
        rest_after_seconds=block.get("rest_after_seconds", 0),
        media_url=block.get("media_url"),
    )


def seed_system_workouts(db: Session) -> int:
    """Seed missing system templates. Returns how many were created.

    It is idempotent by name, so it is safe on every application start.
    """
    existing = {
        name
        for (name,) in db.query(HangboardWorkout.name).filter(
            HangboardWorkout.is_system.is_(True)
        ).all()
    }

    created = 0
    for template in SYSTEM_WORKOUTS:
        if template["name"] in existing:
            continue
        workout = HangboardWorkout(
            owner_id=None,
            name=template["name"],
            description=template.get("description"),
            prep_seconds=template.get("prep_seconds", 10),
            is_system=True,
            is_archived=False,
        )
        db.add(workout)
        db.flush()
        for position, block in enumerate(template["blocks"], start=1):
            row = _block_row(block, position)
            row.workout_id = workout.id
            db.add(row)
        created += 1

    if created:
        db.flush()
    return created
