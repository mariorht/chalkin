"""
Password reset token issuance and reset-email content.

Shared by the admin-triggered reset flow and the public "forgot password"
flow so both issue equivalent single-use, short-lived tokens.
"""
import html
import secrets
from datetime import datetime, timedelta
from typing import Optional

from sqlalchemy.orm import Session

from app.core.config import settings
from app.core.security import hash_token
from app.models.password_reset import PasswordResetToken
from app.models.user import User
from app.services.email import send_email

RESET_TOKEN_TTL_MINUTES = 60


def issue_reset_token(
    db: Session,
    user: User,
    created_by_user_id: Optional[int],
) -> tuple[str, datetime, str]:
    """Invalidate old tokens and persist a new single-use reset token."""
    now = datetime.utcnow()

    # Invalidate any outstanding unused tokens for this user
    db.query(PasswordResetToken).filter(
        PasswordResetToken.user_id == user.id,
        PasswordResetToken.used == False,  # noqa: E712
    ).update({"used": True, "used_at": now}, synchronize_session=False)

    token = secrets.token_urlsafe(32)
    expires_at = now + timedelta(minutes=RESET_TOKEN_TTL_MINUTES)

    reset_token = PasswordResetToken(
        user_id=user.id,
        token_hash=hash_token(token),
        created_by_user_id=created_by_user_id,
        expires_at=expires_at,
        used=False,
    )
    db.add(reset_token)
    db.commit()
    db.refresh(reset_token)

    reset_path = f"/reset-password?token={token}"
    return token, expires_at, reset_path


def reset_email_subject() -> str:
    return "Restablece tu contraseña de Chalkin"


def reset_email_body(username: str) -> str:
    return (
        f"Hola {username},\n\n"
        "Hemos generado un enlace para restablecer la contraseña de tu cuenta "
        "en Chalkin. Puedes crear una nueva contraseña desde aquí:\n\n"
        "{link}\n\n"
        f"El enlace es válido durante {RESET_TOKEN_TTL_MINUTES} minutos y solo "
        "puede usarse una vez.\n\n"
        "Si no has solicitado este cambio, ignora este mensaje.\n\n"
        "Saludos,\nEl equipo de Chalkin"
    )


def reset_email_html(username: str, reset_url: str) -> str:
    safe_name = html.escape(username, quote=True)
    safe_url = html.escape(reset_url, quote=True)
    return (
        "<!doctype html>"
        '<html lang="es">'
        '<body style="margin:0;padding:24px;background:#f5f5f7;'
        'font-family:Arial,Helvetica,sans-serif;color:#1f2937;">'
        '<div style="max-width:520px;margin:0 auto;background:#ffffff;'
        'border-radius:12px;padding:28px;">'
        '<h1 style="margin:0 0 16px;font-size:22px;color:#FF6B35;">Chalkin</h1>'
        f"<p>Hola {safe_name},</p>"
        "<p>Hemos generado un enlace para restablecer la contraseña de tu "
        "cuenta en Chalkin. Puedes crear una nueva contraseña aquí:</p>"
        f'<p style="margin:24px 0;"><a href="{safe_url}" '
        'style="display:inline-block;background:#FF6B35;color:#ffffff;'
        'text-decoration:none;padding:12px 20px;border-radius:8px;'
        'font-weight:bold;">Restablecer contraseña</a></p>'
        '<p style="font-size:14px;color:#6b7280;">Si el botón no funciona, '
        f'copia este enlace en tu navegador:<br><a href="{safe_url}">{safe_url}</a></p>'
        f"<p>El enlace es válido durante {RESET_TOKEN_TTL_MINUTES} minutos y "
        "solo puede usarse una vez.</p>"
        '<p style="font-size:14px;color:#6b7280;">Si no has solicitado este '
        "cambio, ignora este mensaje.</p>"
        "<p>Saludos,<br>El equipo de Chalkin</p>"
        "</div></body></html>"
    )


def reset_url_for(reset_path: str) -> str:
    """Build the absolute reset URL used in emails."""
    return f"{settings.app_public_url.rstrip('/')}{reset_path}"


def send_password_reset_email(user: User, reset_url: str) -> Optional[str]:
    """Send the reset email to the user via the configured provider."""
    return send_email(
        to=user.email,
        subject=reset_email_subject(),
        text=reset_email_body(user.username).replace("{link}", reset_url),
        html=reset_email_html(user.username, reset_url),
    )
