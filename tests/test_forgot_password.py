"""
Tests for the public "forgot password" flow.
"""
import re

from app.core.config import settings
from app.models.password_reset import PasswordResetToken
from app.routers import auth as auth_router
from app.services.email import EmailDeliveryError, EmailNotConfiguredError

GENERIC_MESSAGE = (
    "Si existe una cuenta con ese correo, recibirás un enlace para "
    "restablecer la contraseña."
)


class TestForgotPassword:
    def test_existing_user_receives_reset_email(
        self, client, db, test_user, monkeypatch
    ):
        sent = {}

        def fake_send_email(**kwargs):
            sent.update(kwargs)
            return "email_123"

        monkeypatch.setattr(auth_router, "send_email", fake_send_email)
        monkeypatch.setattr(settings, "app_public_url", "https://chalkin.es")

        response = client.post(
            "/api/auth/forgot-password", json={"email": "test@example.com"}
        )
        assert response.status_code == 200
        assert response.json()["message"] == GENERIC_MESSAGE

        assert sent["to"] == "test@example.com"
        assert sent["subject"]
        match = re.search(r"https://chalkin\.es/reset-password\?token=([A-Za-z0-9_\-]+)", sent["text"])
        assert match, sent["text"]
        assert match.group(0) in sent["html"]

        token_row = db.query(PasswordResetToken).filter(
            PasswordResetToken.user_id == test_user.id
        ).one()
        assert token_row.created_by_user_id is None
        assert token_row.used is False

        # The emailed link works and sets a new password.
        reset = client.post("/api/auth/reset-password", json={
            "token": match.group(1), "new_password": "newpass123"
        })
        assert reset.status_code == 200
        login = client.post("/api/auth/login", json={
            "email": test_user.email, "password": "newpass123"
        })
        assert login.status_code == 200

    def test_unknown_email_gets_same_generic_response(
        self, client, db, monkeypatch
    ):
        called = {"count": 0}

        def fake_send_email(**kwargs):
            called["count"] += 1
            return "email_123"

        monkeypatch.setattr(auth_router, "send_email", fake_send_email)

        response = client.post(
            "/api/auth/forgot-password", json={"email": "nobody@example.com"}
        )
        assert response.status_code == 200
        assert response.json()["message"] == GENERIC_MESSAGE
        assert called["count"] == 0
        assert db.query(PasswordResetToken).count() == 0

    def test_email_lookup_is_case_insensitive(self, client, db, test_user, monkeypatch):
        sent = {}

        def fake_send_email(**kwargs):
            sent.update(kwargs)
            return "email_123"

        monkeypatch.setattr(auth_router, "send_email", fake_send_email)

        response = client.post(
            "/api/auth/forgot-password", json={"email": "TEST@EXAMPLE.COM"}
        )
        assert response.status_code == 200
        assert sent["to"] == "test@example.com"

    def test_invalid_email_rejected(self, client):
        response = client.post(
            "/api/auth/forgot-password", json={"email": "not-an-email"}
        )
        assert response.status_code == 422

    def test_email_fields_are_html_escaped(self, client, db, monkeypatch):
        from app.core.security import get_password_hash
        from app.models.user import User

        user = User(
            username='<b>test</b>',
            email="html@example.com",
            password_hash=get_password_hash("testpass123"),
        )
        db.add(user)
        db.commit()

        sent = {}
        monkeypatch.setattr(
            auth_router,
            "send_email",
            lambda **kwargs: sent.update(kwargs) or "email_123",
        )

        response = client.post(
            "/api/auth/forgot-password", json={"email": "html@example.com"}
        )
        assert response.status_code == 200
        assert "&lt;b&gt;test&lt;/b&gt;" in sent["html"]
        assert "<b>test</b>" not in sent["html"]

    def test_provider_failure_is_not_exposed(self, client, test_user, monkeypatch):
        def fake_send_email(**kwargs):
            raise EmailDeliveryError("provider down")

        monkeypatch.setattr(auth_router, "send_email", fake_send_email)

        response = client.post(
            "/api/auth/forgot-password", json={"email": "test@example.com"}
        )
        assert response.status_code == 200
        assert response.json()["message"] == GENERIC_MESSAGE

    def test_not_configured_is_not_exposed(self, client, test_user, monkeypatch):
        def fake_send_email(**kwargs):
            raise EmailNotConfiguredError("disabled")

        monkeypatch.setattr(auth_router, "send_email", fake_send_email)

        response = client.post(
            "/api/auth/forgot-password", json={"email": "test@example.com"}
        )
        assert response.status_code == 200
        assert response.json()["message"] == GENERIC_MESSAGE

    def test_email_rate_limit(self, client, db, monkeypatch):
        monkeypatch.setattr(
            auth_router, "send_email", lambda **kwargs: "email_123"
        )

        for _ in range(3):
            response = client.post(
                "/api/auth/forgot-password", json={"email": "test@example.com"}
            )
            assert response.status_code == 200

        blocked = client.post(
            "/api/auth/forgot-password", json={"email": "test@example.com"}
        )
        assert blocked.status_code == 429

    def test_ip_rate_limit(self, client, monkeypatch):
        monkeypatch.setattr(
            auth_router, "send_email", lambda **kwargs: "email_123"
        )

        for i in range(10):
            response = client.post(
                "/api/auth/forgot-password",
                json={"email": f"user{i}@example.com"},
            )
            assert response.status_code == 200

        blocked = client.post(
            "/api/auth/forgot-password", json={"email": "user99@example.com"}
        )
        assert blocked.status_code == 429
