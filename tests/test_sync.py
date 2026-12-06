"""
Tests for offline-first idempotency and the /api/sync batch endpoint.
"""
from app.models.ascent import Ascent
from app.models.session import Session as ClimbingSession
from app.models.session_exercise import SessionExercise
from app.models.sense_rep import SenseRep


def _offline_session(gym_id: int, grades, **overrides):
    payload = {
        "client_uuid": "11111111-1111-4111-8111-111111111111",
        "gym_id": gym_id,
        "activity_type": "gym",
        "date": "2026-12-06",
        "title": "Sesión offline",
        "notes": "Grabada sin red",
        "started_at": "2026-12-06T18:00:00Z",
        "ended_at": "2026-12-06T20:00:00Z",
        "ascents": [
            {
                "client_uuid": "22222222-2222-4222-8222-222222222222",
                "grade_id": grades[0].id,
                "status": "flash",
                "attempts": 1,
            },
            {
                "client_uuid": "33333333-3333-4333-8333-333333333333",
                "grade_id": grades[1].id,
                "status": "send",
                "attempts": 3,
            },
        ],
        "exercises": [
            {
                "client_uuid": "44444444-4444-4444-8444-444444444444",
                "exercise_type": "fingerboard",
                "sets": 3,
                "reps": "5",
                "protocol": "7:3",
                "edge_depth_mm": 20,
                "sense_reps": [
                    {
                        "client_uuid": "55555555-5555-4555-8555-555555555555",
                        "set_index": 1,
                        "rep_index": 1,
                        "peak_force_kg": 42.5,
                        "mean_force_kg": 30.1,
                        "rfd_kg_s": 120.0,
                        "tut_s": 7.0,
                        "duration_s": 6.8,
                        "measured_at": "2026-12-06T19:00:00Z",
                    }
                ],
            }
        ],
    }
    payload.update(overrides)
    return payload


class TestSync:
    def test_sync_creates_full_session(
        self, client, auth_headers, db, test_gym, test_grades
    ):
        payload = {"sessions": [_offline_session(test_gym.id, test_grades)]}
        response = client.post("/api/sync", json=payload, headers=auth_headers)

        assert response.status_code == 200
        result = response.json()["results"][0]
        assert result["status"] == "created"
        assert result["session_id"]

        session = db.query(ClimbingSession).filter(
            ClimbingSession.client_uuid == "11111111-1111-4111-8111-111111111111"
        ).one()
        assert session.title == "Sesión offline"
        assert session.started_at.hour == 18
        assert session.ended_at.hour == 20
        assert len(db.query(Ascent).filter(Ascent.session_id == session.id).all()) == 2

        exercise = db.query(SessionExercise).filter(
            SessionExercise.session_id == session.id
        ).one()
        assert exercise.exercise_type == "fingerboard"
        rep = db.query(SenseRep).filter(SenseRep.exercise_id == exercise.id).one()
        assert rep.peak_force_kg == 42.5

    def test_sync_retry_is_idempotent(
        self, client, auth_headers, db, test_gym, test_grades
    ):
        payload = {"sessions": [_offline_session(test_gym.id, test_grades)]}

        first = client.post("/api/sync", json=payload, headers=auth_headers)
        second = client.post("/api/sync", json=payload, headers=auth_headers)

        assert first.status_code == 200
        assert second.status_code == 200
        assert second.json()["results"][0]["status"] == "existing"
        assert db.query(ClimbingSession).count() == 1
        assert db.query(Ascent).count() == 2
        assert db.query(SenseRep).count() == 1

    def test_sync_invalid_session_does_not_discard_other_sessions(
        self, client, auth_headers, db, test_gym, test_grades
    ):
        good = _offline_session(test_gym.id, test_grades)
        bad = _offline_session(
            test_gym.id,
            test_grades,
            client_uuid="99999999-9999-4999-8999-999999999999",
        )
        # A grade from another gym is invalid for this session.
        bad["ascents"][0]["grade_id"] = 999999

        response = client.post(
            "/api/sync", json={"sessions": [good, bad]}, headers=auth_headers
        )

        assert response.status_code == 200
        results = {item["client_uuid"]: item for item in response.json()["results"]}
        assert results["11111111-1111-4111-8111-111111111111"]["status"] == "created"
        assert results["99999999-9999-4999-8999-999999999999"]["status"] == "error"
        assert db.query(ClimbingSession).count() == 1

    def test_sync_adds_children_to_existing_session(
        self, client, auth_headers, db, test_session, test_grades
    ):
        payload = {
            "sessions": [
                {
                    "client_uuid": "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa",
                    "session_id": test_session.id,
                    "ascents": [
                        {
                            "client_uuid": "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb",
                            "grade_id": test_grades[0].id,
                            "status": "send",
                        }
                    ],
                }
            ]
        }
        response = client.post("/api/sync", json=payload, headers=auth_headers)

        assert response.status_code == 200
        result = response.json()["results"][0]
        assert result["status"] == "updated"
        assert result["session_id"] == test_session.id
        assert db.query(Ascent).filter(Ascent.session_id == test_session.id).count() == 1

    def test_direct_session_create_is_idempotent(
        self, client, auth_headers, db, test_gym
    ):
        payload = {
            "client_uuid": "cccccccc-cccc-4ccc-8ccc-cccccccccccc",
            "gym_id": test_gym.id,
            "activity_type": "gym",
            "date": "2026-12-06",
            "started_at": "2026-12-06T18:00:00Z",
            "ended_at": "2026-12-06T20:00:00Z",
        }
        first = client.post("/api/sessions", json=payload, headers=auth_headers)
        second = client.post("/api/sessions", json=payload, headers=auth_headers)

        assert first.status_code == 201
        assert second.status_code == 200
        assert first.json()["id"] == second.json()["id"]
        assert db.query(ClimbingSession).count() == 1

    def test_direct_ascent_create_is_idempotent(
        self, client, auth_headers, db, test_session, test_grades
    ):
        payload = {
            "client_uuid": "dddddddd-dddd-4ddd-8ddd-dddddddddddd",
            "grade_id": test_grades[0].id,
            "status": "flash",
        }
        first = client.post(
            f"/api/sessions/{test_session.id}/ascents",
            json=payload,
            headers=auth_headers,
        )
        second = client.post(
            f"/api/sessions/{test_session.id}/ascents",
            json=payload,
            headers=auth_headers,
        )

        assert first.status_code == 201
        assert second.status_code == 200
        assert first.json()["id"] == second.json()["id"]
        assert db.query(Ascent).count() == 1

    def test_sync_updates_ended_at_on_existing_session(
        self, client, auth_headers, db, test_session
    ):
        payload = {
            "sessions": [
                {
                    "client_uuid": "eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee",
                    "session_id": test_session.id,
                    "ended_at": "2026-12-06T21:30:00Z",
                }
            ]
        }
        response = client.post("/api/sync", json=payload, headers=auth_headers)

        assert response.status_code == 200
        assert response.json()["results"][0]["status"] == "updated"
        db.refresh(test_session)
        assert test_session.ended_at is not None
        assert test_session.ended_at.hour == 21

    def test_sync_requires_auth(self, client):
        response = client.post("/api/sync", json={"sessions": []})
        assert response.status_code == 401
