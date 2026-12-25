"""Refresh-token session tests."""
import time

from jose import jwt

from app.core.config import settings


def _login(client, origin=None):
    headers = {"Origin": origin} if origin else {}
    return client.post(
        "/api/auth/login",
        json={"email": "test@example.com", "password": "testpass123"},
        headers=headers,
    )


def test_mobile_login_returns_refresh_token(client, test_user):
    response = _login(client)
    assert response.status_code == 200
    data = response.json()
    assert data["expires_in"] == settings.access_token_expire_minutes * 60
    assert data["refresh_token"]


def test_refresh_rotates_and_rejects_reuse(client, test_user):
    login = _login(client).json()
    refresh = login["refresh_token"]

    first = client.post("/api/auth/refresh", json={"refresh_token": refresh})
    assert first.status_code == 200
    data = first.json()
    assert data["access_token"]
    assert data["refresh_token"] != refresh

    reused = client.post("/api/auth/refresh", json={"refresh_token": refresh})
    assert reused.status_code == 401


def test_web_login_sets_httponly_cookie(client, test_user):
    response = _login(client, origin="http://testserver")
    assert response.status_code == 200
    assert response.json()["refresh_token"] is None
    cookie = response.headers.get("set-cookie", "")
    assert "chalkin_refresh=" in cookie
    assert "HttpOnly" in cookie
    assert "SameSite=strict" in cookie

    refreshed = client.post(
        "/api/auth/refresh",
        headers={"Origin": "http://testserver"},
    )
    assert refreshed.status_code == 200


def test_refresh_rejects_wrong_origin(client, test_user):
    _login(client, origin="http://testserver")
    response = client.post(
        "/api/auth/refresh",
        headers={"Origin": "http://evil.example"},
    )
    assert response.status_code == 403


def test_logout_revokes_refresh_token(client, test_user):
    data = _login(client).json()
    assert client.post(
        "/api/auth/logout",
        json={"refresh_token": data["refresh_token"]},
    ).status_code == 204
    response = client.post(
        "/api/auth/refresh",
        json={"refresh_token": data["refresh_token"]},
    )
    assert response.status_code == 401


def test_legacy_access_token_without_version_is_rejected(client, test_user):
    now = time.time()
    token = jwt.encode(
        {"sub": str(test_user.id), "iat": now, "exp": now + 3600},
        settings.secret_key,
        algorithm=settings.algorithm,
    )
    response = client.get(
        "/api/auth/me",
        headers={"Authorization": f"Bearer {token}"},
    )
    assert response.status_code == 401


def test_password_change_revokes_existing_refresh_tokens(client, test_user):
    login = _login(client).json()
    access = login["access_token"]
    refresh = login["refresh_token"]

    res = client.patch(
        "/api/auth/me",
        headers={"Authorization": f"Bearer {access}"},
        json={"current_password": "testpass123", "password": "newPassword456"},
    )
    assert res.status_code == 200

    refreshed = client.post("/api/auth/refresh", json={"refresh_token": refresh})
    assert refreshed.status_code == 401


def test_password_reset_revokes_existing_refresh_tokens(client, db, test_user):
    from datetime import datetime, timedelta
    from app.core.security import hash_token
    from app.models.password_reset import PasswordResetToken

    login = _login(client).json()
    refresh = login["refresh_token"]

    raw_reset = "test-reset-token-revoke-refresh"
    db.add(
        PasswordResetToken(
            user_id=test_user.id,
            token_hash=hash_token(raw_reset),
            expires_at=datetime.utcnow() + timedelta(hours=1),
            used=False,
        )
    )
    db.commit()

    res = client.post(
        "/api/auth/reset-password",
        json={"token": raw_reset, "new_password": "resetPassword789"},
    )
    assert res.status_code == 200

    refreshed = client.post("/api/auth/refresh", json={"refresh_token": refresh})
    assert refreshed.status_code == 401
