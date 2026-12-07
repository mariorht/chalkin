"""GPX generation for Strava uploads."""

from datetime import datetime
import xml.etree.ElementTree as ET

from app.routers.strava import generate_gpx_file, generate_gpx_from_points

NS = {"g": "http://www.topografix.com/GPX/1/1"}


def test_gpx_fallback_is_a_small_valid_loop():
    gpx = generate_gpx_file(
        40.4168,
        -3.7038,
        datetime(2026, 12, 7, 18, 0, 0),
        0,
        "Sesión <&>",
        "Descripción <&>",
    )

    root = ET.fromstring(gpx)
    points = root.findall(".//g:trkpt", NS)

    assert len(points) == 5
    assert root.find(".//g:name", NS).text == "Sesión <&>"
    assert root.find(".//g:type", NS).text == "RockClimbing"
    # Duration is clamped to at least one minute.
    times = [point.find("g:time", NS).text for point in points]
    assert times[0] != times[-1]


def test_gpx_from_empty_points_still_returns_valid_xml():
    gpx = generate_gpx_from_points(
        [],
        datetime(2026, 12, 7, 18, 0, 0),
        600,
        "Test",
        "Test",
    )

    root = ET.fromstring(gpx)
    assert len(root.findall(".//g:trkpt", NS)) == 5


class _FakeResponse:
    def __init__(self, payload, status_code=200):
        self._payload = payload
        self.status_code = status_code

    def raise_for_status(self):
        if self.status_code >= 400:
            import httpx

            raise httpx.HTTPStatusError("error", request=None, response=None)

    def json(self):
        return self._payload


class _FakeClient:
    def __init__(self, responses):
        self._responses = responses
        self.calls = 0

    async def __aenter__(self):
        return self

    async def __aexit__(self, exc_type, exc, tb):
        return False

    async def get(self, *args, **kwargs):
        response = self._responses[min(self.calls, len(self._responses) - 1)]
        self.calls += 1
        return response


def test_wait_for_strava_activity_polls_until_activity_id(monkeypatch):
    import asyncio
    from app.routers import strava

    responses = [
        _FakeResponse({"id": 1, "activity_id": None, "error": None}),
        _FakeResponse({"id": 1, "activity_id": None, "error": None}),
        _FakeResponse({"id": 1, "activity_id": 987654321, "error": None}),
    ]
    fake = _FakeClient(responses)

    monkeypatch.setattr(strava.httpx, "AsyncClient", lambda *a, **k: fake)

    async def no_sleep(_seconds):
        return None

    monkeypatch.setattr(strava.asyncio, "sleep", no_sleep)

    assert asyncio.run(strava.wait_for_strava_activity("token", 1)) == 987654321
    assert fake.calls == 3


def test_wait_for_strava_activity_rejects_failed_processing(monkeypatch):
    import asyncio
    import pytest
    from fastapi import HTTPException
    from app.routers import strava

    fake = _FakeClient([
        _FakeResponse({"id": 1, "activity_id": None, "error": "bad file"}),
    ])
    monkeypatch.setattr(strava.httpx, "AsyncClient", lambda *a, **k: fake)

    with pytest.raises(HTTPException) as error:
        asyncio.run(strava.wait_for_strava_activity("token", 1))

    assert error.value.status_code == 400
