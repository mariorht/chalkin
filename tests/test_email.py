"""
Tests for the transactional email service (Nightmail).
"""
import httpx
import pytest

from app.core.config import settings
from app.services import email as email_service
from app.services.email import (
    EmailDeliveryError,
    EmailNotConfiguredError,
    send_email,
)


class FakeResponse:
    def __init__(self, status_code=202, json_body=None, text=""):
        self.status_code = status_code
        self._json_body = json_body if json_body is not None else {}
        self.text = text

    def json(self):
        return self._json_body


def _enable_email(monkeypatch):
    monkeypatch.setattr(settings, "email_enabled", True)
    monkeypatch.setattr(settings, "nightmail_api_key", "nm_test_key")
    monkeypatch.setattr(settings, "email_from", "Chalkin <no-reply@chalkin.es>")
    monkeypatch.setattr(settings, "email_reply_to", None)
    monkeypatch.setattr(
        settings, "nightmail_api_url", "https://nightmail.dev/v1/emails/send"
    )


def test_disabled_email_raises_not_configured(monkeypatch):
    monkeypatch.setattr(settings, "email_enabled", False)

    with pytest.raises(EmailNotConfiguredError):
        send_email(to="user@example.com", subject="Hola", text="Prueba")


def test_missing_api_key_raises_not_configured(monkeypatch):
    _enable_email(monkeypatch)
    monkeypatch.setattr(settings, "nightmail_api_key", None)

    with pytest.raises(EmailNotConfiguredError):
        send_email(to="user@example.com", subject="Hola", text="Prueba")


def test_send_email_posts_payload(monkeypatch):
    _enable_email(monkeypatch)
    captured = {}

    def fake_post(url, json, headers, timeout):
        captured.update(url=url, json=json, headers=headers, timeout=timeout)
        return FakeResponse(status_code=202, json_body={"id": "email_123"})

    monkeypatch.setattr(email_service.httpx, "post", fake_post)

    message_id = send_email(
        to="user@example.com",
        subject="Restablece tu contraseña",
        text="Texto plano",
        html="<p>HTML</p>",
    )

    assert message_id == "email_123"
    assert captured["url"] == "https://nightmail.dev/v1/emails/send"
    assert captured["headers"]["Authorization"] == "Bearer nm_test_key"
    assert captured["json"] == {
        "from": "Chalkin <no-reply@chalkin.es>",
        "to": "user@example.com",
        "subject": "Restablece tu contraseña",
        "text": "Texto plano",
        "html": "<p>HTML</p>",
    }


def test_send_email_rejects_error_status(monkeypatch):
    _enable_email(monkeypatch)

    def fake_post(url, json, headers, timeout):
        return FakeResponse(status_code=422, text='{"error": "bad"}')

    monkeypatch.setattr(email_service.httpx, "post", fake_post)

    with pytest.raises(EmailDeliveryError):
        send_email(to="user@example.com", subject="Hola", text="Prueba")


def test_send_email_network_error(monkeypatch):
    _enable_email(monkeypatch)

    def fake_post(url, json, headers, timeout):
        raise httpx.ConnectError("network down")

    monkeypatch.setattr(email_service.httpx, "post", fake_post)

    with pytest.raises(EmailDeliveryError):
        send_email(to="user@example.com", subject="Hola", text="Prueba")
