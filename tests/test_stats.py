"""
Tests for stats endpoints.
"""
from datetime import date

import pytest


class TestStats:
    """Tests for /api/stats endpoints."""
    
    def test_get_stats_empty(self, client, auth_headers):
        """Test getting stats with no data."""
        response = client.get("/api/stats/me", headers=auth_headers)
        
        assert response.status_code == 200
        data = response.json()
        assert data["total_sessions"] == 0
        assert data["total_ascents"] == 0
        assert data["max_grade_ever"] is None
    
    def test_get_stats_with_data(self, client, auth_headers, test_session, test_ascents):
        """Test getting stats with sessions and ascents."""
        response = client.get("/api/stats/me", headers=auth_headers)
        
        assert response.status_code == 200
        data = response.json()
        
        assert data["total_sessions"] == 1
        assert data["total_ascents"] == 3  # Excludes PROJECT status
        assert data["total_sends"] == 3  # 1 flash + 2 sends
        assert data["total_flashes"] == 1
        assert data["sessions_this_week"] == 1
        assert data["ascents_this_week"] == 4  # Includes all ascents this week
        
        # Grade distribution
        assert len(data["grade_distribution"]) > 0
        
        # Weekly progress (last 8 weeks)
        assert len(data["weekly_progress"]) == 8
    
    def test_get_max_grade(self, client, auth_headers, test_session, test_ascents, test_grades):
        """Test that max grade is calculated correctly."""
        response = client.get("/api/stats/me", headers=auth_headers)
        
        assert response.status_code == 200
        data = response.json()
        
        # Max sent should be "Azul" (difficulty 4) since "Rojo" (difficulty 6) was only a project
        assert data["max_grade_ever"] == "Azul"
        assert data["max_relative_difficulty"] == 4
    
    def test_get_summary(self, client, auth_headers, test_session, test_ascents):
        """Test getting quick summary."""
        response = client.get("/api/stats/summary", headers=auth_headers)
        
        assert response.status_code == 200
        data = response.json()
        
        assert data["sessions_this_week"] == 1
        assert data["ascents_this_week"] == 4
        assert data["sends_this_week"] == 3
        assert data["flashes_this_week"] == 1
        assert "message" in data  # Motivational message
    
    def test_stats_unauthorized(self, client):
        """Test stats access without auth."""
        response = client.get("/api/stats/me")
        
        assert response.status_code == 401
    
    def test_friends_leaderboard(self, client, auth_headers):
        """Test friends leaderboard endpoint."""
        response = client.get("/api/stats/friends-leaderboard", headers=auth_headers)
        
        assert response.status_code == 200
        data = response.json()
        assert "gyms" in data
        assert isinstance(data["gyms"], list)
    
    def test_friends_leaderboard_period_total(self, client, auth_headers):
        """Test friends leaderboard with total period."""
        response = client.get("/api/stats/friends-leaderboard?period=total", headers=auth_headers)
        
        assert response.status_code == 200
        data = response.json()
        assert "gyms" in data
    
    def test_friends_leaderboard_period_year(self, client, auth_headers):
        """Test friends leaderboard with year period filter."""
        response = client.get("/api/stats/friends-leaderboard?period=year", headers=auth_headers)
        
        assert response.status_code == 200
        data = response.json()
        assert "gyms" in data
    
    def test_yearly_stats(self, client, auth_headers):
        """Test yearly stats endpoint."""
        response = client.get("/api/stats/yearly", headers=auth_headers)
        
        assert response.status_code == 200
        data = response.json()
        assert "total_sessions" in data
        assert "total_ascents" in data
        assert "monthly_stats" in data

    def test_wrapped_empty(self, client, auth_headers):
        """Wrapped exists but is empty before the first session."""
        response = client.get("/api/stats/wrapped", headers=auth_headers)

        assert response.status_code == 200
        data = response.json()
        assert data["year"] == date.today().year
        assert data["available"] is False
        assert data["totals"]["sessions"] == 0
        assert data["totals"]["blocks"] == 0
        assert data["tribe"] is None
        assert data["league"] is None

    def test_wrapped_summary(self, client, auth_headers, test_session, test_ascents):
        """The dashboard teaser gets the key numbers in one call."""
        response = client.get("/api/stats/wrapped/summary", headers=auth_headers)

        assert response.status_code == 200
        data = response.json()
        assert data["available"] is True
        assert data["sessions"] == 1
        assert data["blocks"] == 3  # 1 flash + 2 sends (the project does not count)
        assert data["gyms"] == 1
        assert data["max_grade"] == "Azul"

    def test_wrapped_with_data(
        self, client, auth_headers, test_session, test_ascents, test_grades
    ):
        """The full wrapped payload reflects the year's activity."""
        response = client.get("/api/stats/wrapped", headers=auth_headers)

        assert response.status_code == 200
        data = response.json()

        assert data["available"] is True
        assert data["totals"]["sessions"] == 1
        assert data["totals"]["blocks"] == 3
        assert data["totals"]["gyms"] == 1
        assert data["status"]["flash_pct"] == 33  # 1 flash out of 3 blocks

        assert data["top_gym"]["name"] == "Test Climbing Gym"
        assert data["top_gym"]["share_pct"] == 100

        # The most repeated grade is Azul (2 ascents).
        assert data["top_grade"]["label"] == "Azul"
        assert data["top_grade"]["count"] == 2

        # The hardest sent grade is Azul; Rojo was only a project.
        assert data["hardest_grade"]["label"] == "Azul"
        assert data["first_grade"]["label"] == "Verde"

        # The current month contains the three blocks and the best day.
        current_month = date.today().month
        assert data["months"][current_month - 1]["blocks"] == 3
        assert data["best_month"]["month"] == current_month
        assert data["best_day"]["blocks"] == 3

        # One active week and one session day.
        assert data["totals"]["weeks_active"] == 1
        assert data["totals"]["days_active"] == 1
        assert data["tribe"] is None
        assert data["league"] is None

    def test_wrapped_year_filter(
        self, client, auth_headers, test_session, test_ascents
    ):
        """Another year has no activity, so the wrap is empty."""
        response = client.get(
            "/api/stats/wrapped?year=2000", headers=auth_headers
        )

        assert response.status_code == 200
        data = response.json()
        assert data["year"] == 2000
        assert data["available"] is False

    def test_wrapped_defaults_to_latest_active_year(
        self, client, auth_headers, test_session, db
    ):
        """In January the dashboard still finds last year's wrap."""
        last_year = date.today().year - 1
        test_session.date = date(last_year, 6, 15)
        db.commit()

        response = client.get("/api/stats/wrapped", headers=auth_headers)

        assert response.status_code == 200
        data = response.json()
        assert data["year"] == last_year
        assert data["available"] is True

    def test_wrapped_unauthorized(self, client):
        """Wrapped requires authentication."""
        assert client.get("/api/stats/wrapped").status_code == 401
        assert client.get("/api/stats/wrapped/summary").status_code == 401
