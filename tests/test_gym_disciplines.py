"""
Tests for gym boards, rope climbing and the per-discipline ascent fields.
"""
from datetime import date, timedelta

import pytest

from app.models.competition import Competition, CompetitionStatus
from app.models.ascent import AscentStatus
from app.routers.strava import build_ascent_summary


class _FakeGrade:
    def __init__(self, label, discipline="boulder", board_type=None):
        self.label = label
        self.discipline = discipline
        self.board_type = board_type


class _FakeAscent:
    def __init__(self, grade, status=AscentStatus.SEND, **kwargs):
        self.grade = grade
        self.status = status
        self.board_type = kwargs.get("board_type")
        self.climb_name = kwargs.get("climb_name")
        self.angle = kwargs.get("angle")


def test_strava_summary_keeps_disciplines_separate():
    summary = build_ascent_summary(
        [
            _FakeAscent(_FakeGrade("Amarillo"), status=AscentStatus.FLASH),
            _FakeAscent(_FakeGrade("7a+", "rope")),
            _FakeAscent(
                _FakeGrade("6C", "board", "shiny_wall"),
                board_type="shiny_wall",
                climb_name="El gordo",
                angle=30,
            ),
        ]
    )
    assert "Bloques" in summary
    assert "Cuerda" in summary
    assert "Shiny Wall" in summary
    assert "El gordo" in summary
    assert "7a+" in summary



class TestGymDisciplines:
    def test_gym_with_rope_seeds_french_scale(self, client, auth_headers):
        response = client.post(
            "/api/gyms",
            headers=auth_headers,
            json={"name": "Rope Gym", "has_rope": True},
        )
        assert response.status_code == 201
        gym_id = response.json()["id"]

        grades = client.get(
            f"/api/gyms/{gym_id}/grades?discipline=rope"
        ).json()
        labels = [g["label"] for g in grades]
        assert "4a" in labels
        assert "7a+" in labels
        assert "9a" in labels
        assert all(g["discipline"] == "rope" for g in grades)
        assert all(g["color_hex"] for g in grades)

    def test_turning_rope_off_archives_and_on_restores_it(
        self, client, auth_headers
    ):
        gym = client.post(
            "/api/gyms",
            headers=auth_headers,
            json={"name": "Rope Toggle", "has_rope": True},
        ).json()

        off = client.patch(
            f"/api/gyms/{gym['id']}",
            headers=auth_headers,
            json={"has_rope": False},
        )
        assert off.status_code == 200
        grades = client.get(
            f"/api/gyms/{gym['id']}/grades?discipline=rope"
        ).json()
        assert grades and all(not g["is_active"] for g in grades)

        on = client.patch(
            f"/api/gyms/{gym['id']}",
            headers=auth_headers,
            json={"has_rope": True},
        )
        assert on.status_code == 200
        grades = client.get(
            f"/api/gyms/{gym['id']}/grades?discipline=rope"
        ).json()
        assert grades and all(g["is_active"] for g in grades)

    def test_turning_rope_on_later_seeds_scale(self, client, auth_headers, test_gym):
        response = client.patch(
            f"/api/gyms/{test_gym.id}",
            headers=auth_headers,
            json={"has_rope": True},
        )
        assert response.status_code == 200
        assert response.json()["has_rope"] is True

        grades = client.get(
            f"/api/gyms/{test_gym.id}/grades?discipline=rope"
        ).json()
        assert any(g["label"] == "6a" for g in grades)

    def test_add_board_seeds_its_default_scale(self, client, auth_headers, test_gym):
        response = client.post(
            f"/api/gyms/{test_gym.id}/boards",
            headers=auth_headers,
            json={"board_type": "shiny_wall"},
        )
        assert response.status_code == 201
        data = response.json()
        assert data["board_type"] == "shiny_wall"
        assert data["grading_system"] == "font-scale"

        detail = client.get(
            f"/api/gyms/{test_gym.id}?discipline=all"
        ).json()
        assert [b["board_type"] for b in detail["boards"]] == ["shiny_wall"]

        grades = client.get(
            f"/api/gyms/{test_gym.id}/grades"
            "?discipline=board&board_type=shiny_wall"
        ).json()
        labels = [g["label"] for g in grades]
        assert "6C" in labels
        assert "8A" in labels
        assert all(g["board_type"] == "shiny_wall" for g in grades)
        assert all(g["color_hex"] for g in grades)

    def test_quantum_board_uses_v_scale(self, client, auth_headers, test_gym):
        response = client.post(
            f"/api/gyms/{test_gym.id}/boards",
            headers=auth_headers,
            json={"board_type": "quantum"},
        )
        assert response.status_code == 201
        data = response.json()
        assert data["board_type"] == "quantum"
        assert data["grading_system"] == "v-scale"

        grades = client.get(
            f"/api/gyms/{test_gym.id}/grades?discipline=board&board_type=quantum"
        ).json()
        labels = [g["label"] for g in grades]
        assert "V0" in labels
        assert "V1" in labels
        assert all(g["board_type"] == "quantum" for g in grades)

    def test_readding_board_restores_its_grades(
        self, client, auth_headers, test_gym
    ):
        board = client.post(
            f"/api/gyms/{test_gym.id}/boards",
            headers=auth_headers,
            json={"board_type": "shiny_wall"},
        ).json()
        before = client.get(
            f"/api/gyms/{test_gym.id}/grades"
            "?discipline=board&board_type=shiny_wall"
        ).json()
        assert before and all(g["is_active"] for g in before)

        client.delete(
            f"/api/gyms/{test_gym.id}/boards/{board['id']}",
            headers=auth_headers,
        )
        archived = client.get(
            f"/api/gyms/{test_gym.id}/grades"
            "?discipline=board&board_type=shiny_wall"
        ).json()
        assert archived and all(not g["is_active"] for g in archived)

        client.post(
            f"/api/gyms/{test_gym.id}/boards",
            headers=auth_headers,
            json={"board_type": "shiny_wall"},
        )
        restored = client.get(
            f"/api/gyms/{test_gym.id}/grades"
            "?discipline=board&board_type=shiny_wall"
        ).json()
        assert restored and all(g["is_active"] for g in restored)

    def test_same_label_allowed_across_disciplines(
        self, client, auth_headers, test_gym
    ):
        client.post(
            f"/api/gyms/{test_gym.id}/boards",
            headers=auth_headers,
            json={"board_type": "kilter"},
        )
        client.patch(
            f"/api/gyms/{test_gym.id}",
            headers=auth_headers,
            json={"has_rope": True},
        )

        boulder = client.post(
            "/api/grades",
            headers=auth_headers,
            json={
                "gym_id": test_gym.id,
                "label": "Proyecto",
                "relative_difficulty": 5,
            },
        )
        rope = client.post(
            "/api/grades",
            headers=auth_headers,
            json={
                "gym_id": test_gym.id,
                "label": "Proyecto",
                "relative_difficulty": 9,
                "discipline": "rope",
            },
        )
        board = client.post(
            "/api/grades",
            headers=auth_headers,
            json={
                "gym_id": test_gym.id,
                "label": "Proyecto",
                "relative_difficulty": 6,
                "discipline": "board",
                "board_type": "kilter",
            },
        )

        assert boulder.status_code == 201
        assert rope.status_code == 201
        assert board.status_code == 201

    def test_board_grade_needs_board_type(self, client, auth_headers, test_gym):
        response = client.post(
            "/api/grades",
            headers=auth_headers,
            json={
                "gym_id": test_gym.id,
                "label": "6A",
                "relative_difficulty": 5,
                "discipline": "board",
            },
        )
        assert response.status_code == 422

    def test_default_gym_grades_stay_boulder_only(
        self, client, auth_headers, test_gym, test_grades
    ):
        client.patch(
            f"/api/gyms/{test_gym.id}",
            headers=auth_headers,
            json={"has_rope": True},
        )
        response = client.get(f"/api/gyms/{test_gym.id}/grades")
        assert response.status_code == 200
        assert {g["discipline"] for g in response.json()} == {"boulder"}

        detail = client.get(f"/api/gyms/{test_gym.id}")
        assert {g["discipline"] for g in detail.json()["grades"]} == {"boulder"}


class TestDisciplineAscents:
    def _create_route_grade(self, client, auth_headers, gym_id):
        return client.post(
            "/api/grades",
            headers=auth_headers,
            json={
                "gym_id": gym_id,
                "label": "7a+",
                "relative_difficulty": 10,
                "discipline": "rope",
            },
        ).json()

    def _create_board_grade(self, client, auth_headers, gym_id):
        client.post(
            f"/api/gyms/{gym_id}/boards",
            headers=auth_headers,
            json={"board_type": "shiny_wall"},
        )
        grades = client.get(
            f"/api/gyms/{gym_id}/grades"
            "?discipline=board&board_type=shiny_wall"
        ).json()
        return next(g for g in grades if g["label"] == "6C")

    def test_rope_ascent_uses_grade_and_status(
        self, client, auth_headers, test_session
    ):
        grade = self._create_route_grade(
            client, auth_headers, test_session.gym_id
        )
        response = client.post(
            f"/api/sessions/{test_session.id}/ascents",
            headers=auth_headers,
            json={"grade_id": grade["id"], "status": "send"},
        )
        assert response.status_code == 201
        data = response.json()
        assert data["grade_id"] == grade["id"]
        assert data["board_type"] is None
        assert data["climb_name"] is None
        assert data["angle"] is None

    def test_board_ascent_requires_name_and_keeps_angle(
        self, client, auth_headers, test_session
    ):
        grade = self._create_board_grade(
            client, auth_headers, test_session.gym_id
        )
        missing = client.post(
            f"/api/sessions/{test_session.id}/ascents",
            headers=auth_headers,
            json={"grade_id": grade["id"], "status": "flash"},
        )
        assert missing.status_code == 400

        response = client.post(
            f"/api/sessions/{test_session.id}/ascents",
            headers=auth_headers,
            json={
                "grade_id": grade["id"],
                "status": "flash",
                "climb_name": "El gordo",
                "angle": 30,
            },
        )
        assert response.status_code == 201
        data = response.json()
        assert data["climb_name"] == "El gordo"
        assert data["board_type"] == "shiny_wall"
        assert data["angle"] == 30

    def test_board_ascent_cannot_score_in_a_league(
        self, client, db, auth_headers, test_session
    ):
        grade = self._create_board_grade(
            client, auth_headers, test_session.gym_id
        )
        competition = Competition(
            gym_id=test_session.gym_id,
            name="Liga",
            start_date=date.today() - timedelta(days=1),
            end_date=date.today() + timedelta(days=7),
            status=CompetitionStatus.ACTIVE,
        )
        db.add(competition)
        db.commit()
        db.refresh(competition)

        response = client.post(
            f"/api/sessions/{test_session.id}/ascents",
            headers=auth_headers,
            json={
                "grade_id": grade["id"],
                "status": "send",
                "climb_name": "El gordo",
                "competition_id": competition.id,
                "competition_block": 1,
            },
        )
        assert response.status_code == 400
        assert "liga" in response.json()["detail"].lower()

    def test_session_breakdown_counts_each_discipline(
        self, client, auth_headers, test_session, test_grades
    ):
        rope = self._create_route_grade(
            client, auth_headers, test_session.gym_id
        )
        board = self._create_board_grade(
            client, auth_headers, test_session.gym_id
        )

        client.post(
            f"/api/sessions/{test_session.id}/ascents",
            headers=auth_headers,
            json={"grade_id": test_grades[0].id, "status": "flash"},
        )
        client.post(
            f"/api/sessions/{test_session.id}/ascents",
            headers=auth_headers,
            json={"grade_id": rope["id"], "status": "send"},
        )
        client.post(
            f"/api/sessions/{test_session.id}/ascents",
            headers=auth_headers,
            json={
                "grade_id": board["id"],
                "status": "send",
                "climb_name": "El gordo",
                "angle": 30,
            },
        )

        detail = client.get(
            f"/api/sessions/{test_session.id}", headers=auth_headers
        ).json()
        assert detail["boulder_ascents"] == 1
        assert detail["rope_ascents"] == 1
        assert detail["board_ascents"] == 1
        assert detail["max_boulder_grade"] == test_grades[0].label
        assert detail["max_rope_grade"] == "7a+"
        assert detail["max_board_grade"] == "6C"

        listing = client.get("/api/sessions", headers=auth_headers).json()
        session = next(s for s in listing if s["id"] == test_session.id)
        assert session["boulder_ascents"] == 1
        assert session["rope_ascents"] == 1
        assert session["board_ascents"] == 1

    def test_stats_are_split_by_discipline(
        self, client, auth_headers, test_session, test_grades
    ):
        rope = self._create_route_grade(
            client, auth_headers, test_session.gym_id
        )
        board = self._create_board_grade(
            client, auth_headers, test_session.gym_id
        )

        client.post(
            f"/api/sessions/{test_session.id}/ascents",
            headers=auth_headers,
            json={"grade_id": test_grades[0].id, "status": "flash"},
        )
        client.post(
            f"/api/sessions/{test_session.id}/ascents",
            headers=auth_headers,
            json={"grade_id": rope["id"], "status": "send"},
        )
        client.post(
            f"/api/sessions/{test_session.id}/ascents",
            headers=auth_headers,
            json={
                "grade_id": board["id"],
                "status": "send",
                "climb_name": "El gordo",
            },
        )

        stats = client.get("/api/stats/me", headers=auth_headers).json()
        assert stats["total_ascents"] == 1
        assert stats["max_grade_ever"] == test_grades[0].label
        assert stats["rope_stats"]["total_ascents"] == 1
        assert stats["rope_stats"]["max_grade"] == "7a+"
        assert stats["board_stats"]["total_ascents"] == 1
        assert stats["board_stats"]["max_grade"] == "6C"
        assert stats["board_stats"]["by_type"][0]["board_type"] == "shiny_wall"
        assert stats["board_grade_distribution"][0]["board_type"] == "shiny_wall"
