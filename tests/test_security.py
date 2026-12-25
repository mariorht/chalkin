"""
Tests for security-related configuration and OAuth state handling.
"""
from urllib.parse import unquote

import pytest

from app.core.config import Settings
from app.core.security import create_oauth_state, verify_oauth_state


class TestTokenEncryption:
    """Third-party tokens are encrypted at rest (M7)."""

    def test_roundtrip(self):
        from app.core.security import encrypt_token, decrypt_token

        secret = "strava-access-token-abc123"
        encrypted = encrypt_token(secret)
        assert encrypted != secret
        assert decrypt_token(encrypted) == secret

    def test_legacy_plaintext_passthrough(self):
        from app.core.security import decrypt_token

        assert decrypt_token("plain-legacy-token") == "plain-legacy-token"


class TestSecretKeyValidation:
    """SECRET_KEY must be strong outside debug mode (A1)."""

    def test_placeholder_secret_rejected_in_production(self):
        with pytest.raises(Exception):
            Settings(
                debug=False,
                secret_key="your-secret-key-change-in-production",
                _env_file=None,
            )

    def test_empty_secret_rejected_in_production(self):
        with pytest.raises(Exception):
            Settings(debug=False, secret_key="", _env_file=None)

    def test_placeholder_secret_allowed_in_debug(self):
        settings = Settings(
            debug=True,
            secret_key="your-secret-key-change-in-production",
            _env_file=None,
        )
        assert settings.debug is True

    def test_strong_secret_allowed_in_production(self):
        settings = Settings(debug=False, secret_key="a" * 64, _env_file=None)
        assert settings.secret_key == "a" * 64


class TestOAuthState:
    """Signed OAuth state must be unpredictable and tamper-proof (A2)."""

    def test_roundtrip(self):
        state = create_oauth_state(42)
        assert state != "42"
        assert verify_oauth_state(state) == 42

    def test_tampered_signature_rejected(self):
        state = create_oauth_state(42)
        body, _, signature = state.partition(".")
        flipped = "A" if signature[0] != "A" else "B"
        assert verify_oauth_state(f"{body}.{flipped}{signature[1:]}") is None

    def test_tampered_body_rejected(self):
        state = create_oauth_state(42)
        _, _, signature = state.partition(".")
        forged_body = create_oauth_state(1).partition(".")[0]
        assert verify_oauth_state(f"{forged_body}.{signature}") is None

    def test_expired_state_rejected(self):
        assert verify_oauth_state(create_oauth_state(42, ttl_seconds=-1)) is None

    def test_garbage_state_rejected(self):
        assert verify_oauth_state("not-a-valid-state") is None

    def test_consume_oauth_state_is_single_use_and_checks_cookie_nonce(self):
        from app.core.security import consume_oauth_state

        state = create_oauth_state(42, client_nonce="browser-secret-nonce")
        # Wrong or missing cookie nonce must be rejected
        assert consume_oauth_state(state, client_nonce=None) is None
        assert consume_oauth_state(state, client_nonce="wrong-nonce") is None
        # Correct cookie nonce succeeds once
        assert consume_oauth_state(state, client_nonce="browser-secret-nonce") == 42
        # Replay of the same state is rejected
        assert consume_oauth_state(state, client_nonce="browser-secret-nonce") is None


class TestSecurityHeaders:
    def test_security_headers_present(self, client):
        response = client.get("/health")
        assert response.headers["X-Content-Type-Options"] == "nosniff"
        assert response.headers["X-Frame-Options"] == "DENY"
        assert "frame-ancestors 'none'" in response.headers["Content-Security-Policy"]

    def test_cors_rejects_unknown_origin(self, client):
        response = client.get("/health", headers={"Origin": "https://evil.example"})
        assert (
            response.headers.get("access-control-allow-origin")
            != "https://evil.example"
        )


class TestStravaOAuthEndpoints:
    def test_connect_uses_signed_state(self, client, auth_headers, test_user, monkeypatch):
        from app.core.config import settings

        monkeypatch.setattr(settings, "strava_client_id", "12345")
        monkeypatch.setattr(settings, "strava_redirect_uri", "http://localhost/cb")

        response = client.get("/api/strava/connect", headers=auth_headers)
        assert response.status_code == 200

        auth_url = response.json()["auth_url"]
        state = unquote(auth_url.split("state=")[1])
        assert state != str(test_user.id)
        assert verify_oauth_state(state) == test_user.id

    def test_callback_rejects_invalid_state(self, client):
        response = client.get(
            "/api/strava/callback", params={"code": "x", "state": "garbage"}
        )
        assert response.status_code == 400

    def test_callback_rejects_missing_state(self, client):
        response = client.get("/api/strava/callback", params={"code": "x"})
        assert response.status_code == 400


class TestPushSSRFProtection:
    def test_notifications_router_disabled(self, client, auth_headers):
        res = client.post(
            "/api/notifications/subscribe",
            headers=auth_headers,
            json={"endpoint": "http://127.0.0.1:8001/health", "p256dh": "a", "auth": "b"},
        )
        assert res.status_code == 404

    def test_push_endpoint_allowlist(self):
        from app.services.push import is_allowed_push_endpoint

        assert is_allowed_push_endpoint("https://fcm.googleapis.com/fcm/send/abc123")
        assert is_allowed_push_endpoint("https://updates.push.services.mozilla.com/wpush/v2/xyz")
        assert is_allowed_push_endpoint("https://web.push.apple.com/QBS123")
        assert is_allowed_push_endpoint("https://wns2-par02p.notify.windows.com/w/?token=1")

        assert not is_allowed_push_endpoint("http://127.0.0.1:8001/health")
        assert not is_allowed_push_endpoint("http://169.254.169.254/latest/meta-data/")
        assert not is_allowed_push_endpoint("https://evil.example/push")
        assert not is_allowed_push_endpoint("https://fcm.googleapis.com:8443/send")
        assert not is_allowed_push_endpoint("https://user:pass@fcm.googleapis.com/send")
        assert not is_allowed_push_endpoint("https://evil-fcm.googleapis.com.attacker.tld/send")
