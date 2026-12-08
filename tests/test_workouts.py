"""
Tests for hangboard workout templates and workout-linked session exercises.
"""
from datetime import date

from app.core.security import create_access_token
from app.models.session_exercise import SessionExercise
from app.models.workout import HangboardWorkout


def _workout_payload():
    return {
        "name": "Test workout",
        "description": "Rutina de prueba",
        "prep_seconds": 5,
        "blocks": [
            {
                "name": "Block A",
                "exercise_type": "fingerboard",
                "edge_depth_mm": 20,
                "hand": "both",
                "grip": "half_crimp",
                "sets": 2,
                "reps": 3,
                "work_seconds": 10,
                "rest_seconds": 20,
                "set_rest_seconds": 60,
                "rest_after_seconds": 30,
            },
            {
                "name": "Block B",
                "sets": 1,
                "reps": 1,
                "work_seconds": 30,
                "rest_seconds": 0,
                "set_rest_seconds": 0,
                "rest_after_seconds": 0,
            },
        ],
    }


def test_system_templates_are_seeded(client, auth_headers):
    response = client.get("/api/workouts?scope=system", headers=auth_headers)
    assert response.status_code == 200
    data = response.json()
    assert len(data) >= 6
    assert all(w["is_system"] for w in data)
    assert all(w["total_seconds"] > 0 for w in data)


def test_submax_template_reps_match_the_protocol(client, auth_headers):
    data = client.get("/api/workouts?scope=system", headers=auth_headers).json()
    submax = next(w for w in data if w["name"] == "Sub-max diario")
    assert [block["name"] for block in submax["blocks"]] == [
        "Semiarqueo",
        "Extensión 3 dedos",
        "Extensión índice-medio",
        "Extensión medio-anular",
        "Semiarqueo índice-medio",
        "Semiarqueo medio-anular",
    ]
    assert [block["grip"] for block in submax["blocks"]] == [
        "semi_arch",
        "extension",
        "extension",
        "extension",
        "semi_arch",
        "semi_arch",
    ]
    assert [block["reps"] for block in submax["blocks"]] == [6, 6, 2, 2, 2, 2]
    assert all(block["rest_after_seconds"] == 0 for block in submax["blocks"])
    # 10s prep + 3m20s work + 4m40s rest between reps + 5 x 10s block prep
    assert submax["total_seconds"] == 540


def test_create_personal_workout_and_total(client, auth_headers):
    response = client.post(
        "/api/workouts", headers=auth_headers, json=_workout_payload()
    )
    assert response.status_code == 201
    data = response.json()
    assert data["name"] == "Test workout"
    assert data["is_system"] is False
    assert len(data["blocks"]) == 2
    assert data["blocks"][0]["position"] == 1
    # 5s prep + 230s of blocks + 10s preparation before Block B
    # (rest_after_seconds is not counted: the pause is manual).
    assert data["total_seconds"] == 245


def test_workout_block_validation(client, auth_headers):
    payload = _workout_payload()
    payload["blocks"][0]["sets"] = 0
    response = client.post("/api/workouts", headers=auth_headers, json=payload)
    assert response.status_code == 422


def test_system_templates_are_read_only(client, auth_headers):
    system = client.get("/api/workouts?scope=system", headers=auth_headers).json()[0]

    patch = client.patch(
        f"/api/workouts/{system['id']}",
        headers=auth_headers,
        json={"name": "Hackeado"},
    )
    assert patch.status_code == 403

    delete = client.delete(
        f"/api/workouts/{system['id']}", headers=auth_headers
    )
    assert delete.status_code == 403

    duplicate = client.post(
        f"/api/workouts/{system['id']}/duplicate", headers=auth_headers
    )
    assert duplicate.status_code == 201
    copy = duplicate.json()
    assert copy["is_system"] is False
    assert copy["source_workout_id"] == system["id"]
    assert copy["name"].startswith("Copia de ")
    assert len(copy["blocks"]) == len(system["blocks"])


def test_personal_workout_is_private(
    client, db, auth_headers, create_user
):
    workout = client.post(
        "/api/workouts", headers=auth_headers, json=_workout_payload()
    ).json()

    other = create_user("other", "other@example.com", "password123")
    other_headers = {
        "Authorization": f"Bearer {create_access_token(data={'sub': str(other.id)})}"
    }
    response = client.get(
        f"/api/workouts/{workout['id']}", headers=other_headers
    )
    assert response.status_code == 404


def test_update_workout_blocks_in_place(client, auth_headers):
    workout = client.post(
        "/api/workouts", headers=auth_headers, json=_workout_payload()
    ).json()
    first_block = workout["blocks"][0]

    payload = {
        "name": "Renombrado",
        "blocks": [
            {
                "id": first_block["id"],
                "name": "Block A actualizado",
                "sets": 3,
                "reps": 2,
                "work_seconds": 8,
                "rest_seconds": 12,
                "set_rest_seconds": 40,
                "rest_after_seconds": 0,
            }
        ],
    }
    response = client.patch(
        f"/api/workouts/{workout['id']}", headers=auth_headers, json=payload
    )
    assert response.status_code == 200
    data = response.json()
    assert data["name"] == "Renombrado"
    assert len(data["blocks"]) == 1
    assert data["blocks"][0]["id"] == first_block["id"]
    assert data["blocks"][0]["name"] == "Block A actualizado"


def test_removing_block_keeps_session_exercise_history(
    client, db, auth_headers, test_session
):
    workout = client.post(
        "/api/workouts", headers=auth_headers, json=_workout_payload()
    ).json()
    block = workout["blocks"][0]
    exercise = client.post(
        f"/api/sessions/{test_session.id}/exercises",
        headers=auth_headers,
        json={
            "exercise_type": "fingerboard",
            "workout_id": workout["id"],
            "workout_block_id": block["id"],
            "completed_reps": 6,
        },
    ).json()

    response = client.patch(
        f"/api/workouts/{workout['id']}",
        headers=auth_headers,
        json={"blocks": [{"name": "Solo queda este"}]},
    )
    assert response.status_code == 200

    db.expire_all()
    kept = db.query(SessionExercise).filter(
        SessionExercise.id == exercise["id"]
    ).one()
    assert kept.workout_block_id is None
    assert kept.workout_name == workout["name"]
    assert kept.completed_reps == 6


def test_session_exercise_links_to_workout(
    client, auth_headers, test_session
):
    workout = client.post(
        "/api/workouts", headers=auth_headers, json=_workout_payload()
    ).json()
    block = workout["blocks"][0]

    response = client.post(
        f"/api/sessions/{test_session.id}/exercises",
        headers=auth_headers,
        json={
            "exercise_type": "fingerboard",
            "sets": block["sets"],
            "reps": str(block["reps"]),
            "protocol": "10:20",
            "edge_depth_mm": 20,
            "workout_id": workout["id"],
            "workout_block_id": block["id"],
            "completed_sets": 2,
            "completed_reps": 6,
            "actual_work_seconds": 60,
        },
    )
    assert response.status_code == 201
    data = response.json()
    assert data["workout_id"] == workout["id"]
    assert data["workout_block_id"] == block["id"]
    assert data["workout_name"] == workout["name"]
    assert data["completed_sets"] == 2
    assert data["completed_reps"] == 6
    assert data["actual_work_seconds"] == 60


def test_sync_exercise_with_workout(
    client, db, auth_headers, test_session
):
    workout = client.post(
        "/api/workouts", headers=auth_headers, json=_workout_payload()
    ).json()
    block = workout["blocks"][0]

    payload = {
        "sessions": [
            {
                "client_uuid": "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa",
                "session_id": test_session.id,
                "gym_id": test_session.gym_id,
                "activity_type": "gym",
                "date": str(test_session.date),
                "started_at": f"{test_session.date}T18:00:00Z",
                "exercises": [
                    {
                        "client_uuid": "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb",
                        "exercise_type": "fingerboard",
                        "sets": 1,
                        "reps": "6",
                        "protocol": "10:20",
                        "workout_id": workout["id"],
                        "workout_block_id": block["id"],
                        "completed_sets": 1,
                        "completed_reps": 6,
                        "actual_work_seconds": 60,
                    }
                ],
            }
        ]
    }
    response = client.post("/api/sync", json=payload, headers=auth_headers)
    assert response.status_code == 200

    exercise = db.query(SessionExercise).filter(
        SessionExercise.client_uuid == "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb"
    ).one()
    assert exercise.workout_id == workout["id"]
    assert exercise.workout_block_id == block["id"]
    assert exercise.workout_name == workout["name"]
    assert exercise.completed_reps == 6
