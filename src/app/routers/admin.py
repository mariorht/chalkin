"""
Admin router - user lookup, password reset link generation and email delivery.

Admins cannot set passwords directly; they generate a single-use reset link and
either send it to the user by email or deliver it to the user themselves.
"""
import html
import secrets
from datetime import datetime, timedelta
from typing import List, Optional
from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy import or_
from sqlalchemy.orm import Session

from app.db.base import get_db
from app.core.config import settings
from app.core.deps import get_current_admin
from app.core.security import hash_token
from app.models.user import User
from app.models.gym import Gym
from app.models.password_reset import PasswordResetToken
from app.schemas.admin import (
    AdminUserResult,
    PasswordResetEmailResult,
    PasswordResetLink,
)
from app.schemas.gym import GymResponse, GymVerificationUpdate
from app.services.email import (
    EmailDeliveryError,
    EmailNotConfiguredError,
    send_email,
)

router = APIRouter(prefix="/admin", tags=["Admin"])

# Reset links are short-lived compared to invitations
RESET_TOKEN_TTL_MINUTES = 60


@router.get("/me", response_model=AdminUserResult)
def admin_me(current_admin: User = Depends(get_current_admin)):
    """Return the current admin. Used by the admin page to gate access."""
    return current_admin


@router.patch("/gyms/{gym_id}/verification", response_model=GymResponse)
def set_gym_verification(
    gym_id: int,
    data: GymVerificationUpdate,
    db: Session = Depends(get_db),
    current_admin: User = Depends(get_current_admin),
):
    """
    Verify or unverify a gym (admin only).

    Verified gyms can no longer be edited by regular users.
    """
    gym = db.query(Gym).filter(Gym.id == gym_id).first()
    if not gym:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Gym not found",
        )

    gym.is_verified = data.is_verified
    gym.verified_at = datetime.utcnow() if data.is_verified else None

    db.commit()
    db.refresh(gym)

    return gym


@router.get("/users", response_model=List[AdminUserResult])
def search_users(
    q: Optional[str] = None,
    limit: int = 20,
    db: Session = Depends(get_db),
    current_admin: User = Depends(get_current_admin),
):
    """Search users by username or email (admin only)."""
    limit = max(1, min(limit, 50))
    query = db.query(User)

    if q:
        term = f"%{q.strip()}%"
        query = query.filter(or_(User.username.ilike(term), User.email.ilike(term)))

    return query.order_by(User.created_at.desc()).limit(limit).all()


def _issue_reset_token(
    db: Session,
    user: User,
    created_by_user_id: int,
):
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


def _reset_email_subject() -> str:
    return "Restablece tu contraseña de Chalkin"


def _reset_email_body(username: str) -> str:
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


def _reset_email_html(username: str, reset_url: str) -> str:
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


@router.post("/users/{user_id}/password-reset", response_model=PasswordResetLink)
def create_password_reset(
    user_id: int,
    db: Session = Depends(get_db),
    current_admin: User = Depends(get_current_admin),
):
    """
    Generate a single-use password reset link for a user.

    Any previous unused reset tokens for that user are invalidated.
    """
    user = db.query(User).filter(User.id == user_id).first()
    if not user:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="User not found",
        )

    token, expires_at, reset_path = _issue_reset_token(
        db, user, current_admin.id
    )

    return PasswordResetLink(
        reset_path=reset_path,
        token=token,
        expires_at=expires_at,
        email_subject=_reset_email_subject(),
        email_body=_reset_email_body(user.username),
    )


@router.post(
    "/users/{user_id}/password-reset/email",
    response_model=PasswordResetEmailResult,
)
def send_password_reset_email(
    user_id: int,
    db: Session = Depends(get_db),
    current_admin: User = Depends(get_current_admin),
):
    """
    Generate a single-use reset link and email it to the user via Nightmail.

    The reset link is also returned so the admin can deliver it manually if
    the email cannot be sent.
    """
    user = db.query(User).filter(User.id == user_id).first()
    if not user:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="User not found",
        )

    token, expires_at, reset_path = _issue_reset_token(
        db, user, current_admin.id
    )
    reset_url = f"{settings.app_public_url.rstrip('/')}{reset_path}"
    email_subject = _reset_email_subject()
    email_body = _reset_email_body(user.username)

    try:
        send_email(
            to=user.email,
            subject=email_subject,
            text=email_body.replace("{link}", reset_url),
            html=_reset_email_html(user.username, reset_url),
        )
    except EmailNotConfiguredError as exc:
        raise HTTPException(
            status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
            detail="El envío de email no está configurado",
        ) from exc
    except EmailDeliveryError as exc:
        raise HTTPException(
            status_code=status.HTTP_502_BAD_GATEWAY,
            detail="No se pudo enviar el email. Genera un enlace nuevo e inténtalo de nuevo.",
        ) from exc

    return PasswordResetEmailResult(
        reset_path=reset_path,
        token=token,
        expires_at=expires_at,
        email_subject=email_subject,
        email_body=email_body,
        email_sent=True,
        sent_to=user.email,
    )
