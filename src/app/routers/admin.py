"""
Admin router - user lookup, password reset link generation and email delivery.

Admins cannot set passwords directly; they generate a single-use reset link and
either send it to the user by email or deliver it to the user themselves.
"""
from datetime import datetime
from typing import List, Optional
from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy import or_
from sqlalchemy.orm import Session

from app.db.base import get_db
from app.core.deps import get_current_admin
from app.models.user import User
from app.models.gym import Gym
from app.schemas.admin import (
    AdminUserResult,
    PasswordResetEmailResult,
    PasswordResetLink,
)
from app.schemas.gym import GymResponse, GymVerificationUpdate
from app.services.email import EmailDeliveryError, EmailNotConfiguredError
from app.services.password_reset import (
    issue_reset_token,
    reset_email_body,
    reset_email_subject,
    reset_url_for,
    send_password_reset_email as deliver_reset_email,
)

router = APIRouter(prefix="/admin", tags=["Admin"])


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

    token, expires_at, reset_path = issue_reset_token(
        db, user, current_admin.id
    )

    return PasswordResetLink(
        reset_path=reset_path,
        token=token,
        expires_at=expires_at,
        email_subject=reset_email_subject(),
        email_body=reset_email_body(user.username),
    )


@router.post(
    "/users/{user_id}/password-reset/email",
    response_model=PasswordResetEmailResult,
)
def email_password_reset(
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

    token, expires_at, reset_path = issue_reset_token(
        db, user, current_admin.id
    )
    reset_url = reset_url_for(reset_path)
    email_subject = reset_email_subject()
    email_body = reset_email_body(user.username)

    try:
        deliver_reset_email(user, reset_url)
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
