"""
Transactional email delivery through Nightmail.

Nightmail exposes a minimal HTTP API (POST /v1/emails/send) on top of Amazon
SES. When email delivery is disabled (the default outside production), no
network call is made so local development and tests never send real mail.
"""
import logging
from typing import Optional

import httpx

from app.core.config import settings

logger = logging.getLogger(__name__)


class EmailNotConfiguredError(RuntimeError):
    """Raised when transactional email is disabled or lacks an API key."""


class EmailDeliveryError(RuntimeError):
    """Raised when Nightmail cannot be reached or rejects the message."""


def send_email(
    *,
    to: str,
    subject: str,
    text: str,
    html: Optional[str] = None,
) -> Optional[str]:
    """Queue a transactional email via Nightmail and return its message id.

    Raises EmailNotConfiguredError if email delivery is disabled and
    EmailDeliveryError if the provider call fails.
    """
    if not settings.email_enabled:
        raise EmailNotConfiguredError("Email delivery is disabled")
    if not settings.nightmail_api_key:
        raise EmailNotConfiguredError("NIGHTMAIL_API_KEY is not configured")

    payload = {
        "from": settings.email_from,
        "to": to,
        "subject": subject,
        "text": text,
    }
    if html:
        payload["html"] = html
    if settings.email_reply_to:
        payload["replyTo"] = settings.email_reply_to

    headers = {
        "Authorization": f"Bearer {settings.nightmail_api_key}",
        "Content-Type": "application/json",
    }

    try:
        response = httpx.post(
            settings.nightmail_api_url,
            json=payload,
            headers=headers,
            timeout=10.0,
        )
    except httpx.HTTPError as exc:
        logger.error("Nightmail request failed: %s", exc)
        raise EmailDeliveryError("No se pudo conectar con el servicio de email") from exc

    if response.status_code >= 400:
        logger.error(
            "Nightmail rejected email (status=%s): %s",
            response.status_code,
            response.text[:500],
        )
        raise EmailDeliveryError("El servicio de email rechazó el mensaje")

    message_id = None
    try:
        body = response.json()
        if isinstance(body, dict):
            message_id = body.get("id")
    except ValueError:
        pass

    logger.info("Email queued via Nightmail id=%s", message_id)
    return message_id
