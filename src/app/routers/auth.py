"""
Authentication router - register, login, profile.
"""
import logging
import os
import uuid
from datetime import datetime, timedelta
from typing import Optional
from urllib.parse import urlsplit
from fastapi import APIRouter, BackgroundTasks, Depends, HTTPException, status, UploadFile, File, Request, Response
from sqlalchemy import func
from sqlalchemy.orm import Session

from app.db.base import get_db
from app.core.security import (
    verify_password,
    get_password_hash,
    create_access_token,
    hash_token,
    generate_refresh_token,
)
from app.core.deps import get_current_user
from app.core.config import settings
from app.core.ratelimit import SlidingWindowLimiter
from app.models.user import User
from app.models.invitation import Invitation
from app.models.password_reset import PasswordResetToken
from app.models.refresh_token import RefreshToken
from app.models.friendship import Friendship
from app.models.push_subscription import PushSubscription
from app.models.strava_connection import StravaConnection
from app.models.achievement import UserAchievement
from app.services.achievements import safe_sync_user_achievements
from app.services.email import EmailDeliveryError, EmailNotConfiguredError, send_email
from app.services.password_reset import (
    issue_reset_token,
    reset_email_body,
    reset_email_html,
    reset_email_subject,
    reset_url_for,
)
from app.schemas.user import (
    UserCreate,
    UserResponse,
    UserLogin,
    Token,
    UserUpdate,
    RefreshRequest,
    DeleteAccountRequest,
    ForgotPasswordRequest,
    ForgotPasswordResponse,
)
from app.schemas.admin import PasswordResetRequest, PasswordResetResponse

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/auth", tags=["Authentication"])

# Directory for profile pictures (inside data_dir for persistence)
# With fallback to app/uploads if data_dir is not writable
_data_dir = os.path.abspath(settings.data_dir)
_base_dir = os.path.dirname(os.path.abspath(__file__))
try:
    _test_dir = os.path.join(_data_dir, "uploads", "profiles")
    os.makedirs(_test_dir, exist_ok=True)
    PROFILE_PICS_DIR = _test_dir
except PermissionError:
    PROFILE_PICS_DIR = os.path.join(os.path.dirname(_base_dir), "uploads", "profiles")
    os.makedirs(PROFILE_PICS_DIR, exist_ok=True)

# Canonical image MIME types we accept, mapped to the extension we store.
_ALLOWED_IMAGE_TYPES = {
    "image/jpeg": "jpg",
    "image/png": "png",
    "image/gif": "gif",
    "image/webp": "webp",
}


def detect_image_type(content: bytes) -> Optional[str]:
    """Detect the real image type from magic bytes (never trust the client)."""
    if content.startswith(b"\xff\xd8\xff"):
        return "image/jpeg"
    if content.startswith(b"\x89PNG\r\n\x1a\n"):
        return "image/png"
    if content[:6] in (b"GIF87a", b"GIF89a"):
        return "image/gif"
    if content[:4] == b"RIFF" and content[8:12] == b"WEBP":
        return "image/webp"
    return None


# Valid bcrypt hash used to equalize login timing for unknown emails.
_DUMMY_PASSWORD_HASH = get_password_hash("chalkin-dummy-password")

# Allow 10 failed login attempts per email/IP and 30 per IP per 15 minutes.
_login_limiter = SlidingWindowLimiter(max_attempts=10, window_seconds=900)
_login_ip_limiter = SlidingWindowLimiter(max_attempts=30, window_seconds=900)
_register_limiter = SlidingWindowLimiter(max_attempts=10, window_seconds=3600)
_reset_limiter = SlidingWindowLimiter(max_attempts=10, window_seconds=900)
_refresh_limiter = SlidingWindowLimiter(max_attempts=60, window_seconds=300)
_forgot_ip_limiter = SlidingWindowLimiter(max_attempts=10, window_seconds=900)
_forgot_email_limiter = SlidingWindowLimiter(max_attempts=3, window_seconds=900)


REFRESH_COOKIE = "chalkin_refresh"


def _is_web_client(request: Request) -> bool:
    """Browsers send Origin on cross/same-origin POSTs; native clients do not."""
    return bool(request.headers.get("origin"))


def _origin_matches_host(request: Request) -> bool:
    origin = request.headers.get("origin")
    if not origin:
        return True
    return urlsplit(origin).netloc == request.headers.get("host", "")


def _issue_refresh_token(db: Session, user_id: int, request: Request) -> str:
    raw = generate_refresh_token()
    db.add(
        RefreshToken(
            user_id=user_id,
            token_hash=hash_token(raw),
            expires_at=datetime.utcnow()
            + timedelta(days=settings.refresh_token_expire_days),
            user_agent=(request.headers.get("user-agent") or "")[:255],
        )
    )
    db.commit()
    return raw


def _set_refresh_cookie(response: Response, token: str) -> None:
    response.set_cookie(
        key=REFRESH_COOKIE,
        value=token,
        max_age=settings.refresh_token_expire_days * 24 * 60 * 60,
        httponly=True,
        samesite="strict",
        secure=settings.cookie_secure,
        path="/api/auth",
    )


def _client_ip(request: Request) -> str:
    """Best-effort client IP, honouring the reverse proxy headers."""
    forwarded = request.headers.get("x-forwarded-for")
    if forwarded:
        return forwarded.split(",")[0].strip()
    return request.headers.get("x-real-ip") or (
        request.client.host if request.client else "unknown"
    )


@router.post("/register", response_model=UserResponse, status_code=status.HTTP_201_CREATED)
def register(user_data: UserCreate, request: Request, db: Session = Depends(get_db)):
    """
    Register a new user account.
    Requires a valid invitation token.
    """
    if not _register_limiter.allow(_client_ip(request)):
        raise HTTPException(
            status_code=status.HTTP_429_TOO_MANY_REQUESTS,
            detail="Too many registration attempts. Please try again later.",
        )
    # Validate invitation token
    if not user_data.invitation_token:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Invitation token is required for registration"
        )
    
    invitation = db.query(Invitation).filter(
        Invitation.token == hash_token(user_data.invitation_token)
    ).first()
    
    if not invitation:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Invalid invitation token"
        )
    
    # Check if invitation has been used
    if invitation.used:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="This invitation has already been used"
        )
    
    # Check if invitation has expired
    if datetime.utcnow() > invitation.expires_at:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="This invitation has expired"
        )
    
    # Check if email already exists
    existing_user = db.query(User).filter(User.email == user_data.email).first()
    if existing_user:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Email already registered"
        )
    
    # Check if username already exists
    existing_username = db.query(User).filter(User.username == user_data.username).first()
    if existing_username:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Username already taken"
        )
    
    # Create user and atomically claim invitation in a single transaction
    now = datetime.utcnow()
    user = User(
        username=user_data.username,
        email=user_data.email,
        password_hash=get_password_hash(user_data.password),
        home_gym_id=user_data.home_gym_id
    )
    db.add(user)
    db.flush()

    claimed = (
        db.query(Invitation)
        .filter(
            Invitation.id == invitation.id,
            Invitation.used == False,  # noqa: E712
            Invitation.expires_at >= now,
        )
        .update(
            {"used": True, "used_by_user_id": user.id, "used_at": now},
            synchronize_session=False,
        )
    )
    if claimed != 1:
        db.rollback()
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="This invitation has already been used or expired"
        )

    db.commit()
    db.refresh(user)
    return user


@router.post("/login", response_model=Token)
def login(
    credentials: UserLogin,
    request: Request,
    response: Response,
    db: Session = Depends(get_db),
):
    """
    Login and get access token.
    """
    ip = _client_ip(request)
    limiter_key = f"{ip}:{credentials.email.lower()}"
    if not _login_ip_limiter.allow(ip) or not _login_limiter.allow(limiter_key):
        raise HTTPException(
            status_code=status.HTTP_429_TOO_MANY_REQUESTS,
            detail="Too many login attempts. Please try again later.",
        )
    
    user = db.query(User).filter(User.email == credentials.email).first()
    
    if not user:
        # Run a dummy hash verification so the response time does not reveal
        # whether the email exists (user enumeration via timing).
        verify_password(credentials.password, _DUMMY_PASSWORD_HASH)
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Incorrect email or password",
            headers={"WWW-Authenticate": "Bearer"},
        )
    
    if not verify_password(credentials.password, user.password_hash):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Incorrect email or password",
            headers={"WWW-Authenticate": "Bearer"},
        )
    
    # Successful login clears the failed-attempt counter.
    _login_limiter.reset(limiter_key)
    
    access_token = create_access_token(
        data={"sub": str(user.id)},
        expires_delta=timedelta(minutes=settings.access_token_expire_minutes)
    )
    refresh_token = _issue_refresh_token(db, user.id, request)
    web = _is_web_client(request)
    if web:
        _set_refresh_cookie(response, refresh_token)

    return Token(
        access_token=access_token,
        expires_in=settings.access_token_expire_minutes * 60,
        refresh_token=None if web else refresh_token,
        user={"id": user.id, "username": user.username, "email": user.email, "profile_picture": user.profile_picture}
    )


@router.post("/refresh", response_model=Token)
def refresh_session(
    request: Request,
    response: Response,
    data: Optional[RefreshRequest] = None,
    db: Session = Depends(get_db),
):
    """Rotate a refresh token and issue a fresh short-lived access token."""
    if not _refresh_limiter.allow(_client_ip(request)):
        raise HTTPException(
            status_code=status.HTTP_429_TOO_MANY_REQUESTS,
            detail="Too many refresh attempts. Please try again later.",
        )
    if not _origin_matches_host(request):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Invalid origin",
        )

    raw = (data.refresh_token if data else None) or request.cookies.get(REFRESH_COOKIE)
    if not raw:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Missing refresh token",
        )

    stored = (
        db.query(RefreshToken)
        .filter(RefreshToken.token_hash == hash_token(raw))
        .first()
    )
    now = datetime.utcnow()
    if not stored or stored.revoked or stored.expires_at < now:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Invalid or expired refresh token",
        )

    user = db.query(User).filter(User.id == stored.user_id).first()
    if not user:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="User not found",
        )

    if user.password_changed_at is not None:
        created_at = stored.created_at.replace(tzinfo=None)
        changed_at = user.password_changed_at.replace(tzinfo=None)
        if created_at < changed_at:
            stored.revoked = True
            db.commit()
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail="Refresh token invalidated by a password change",
            )

    stored.revoked = True
    stored.last_used_at = now
    db.commit()

    new_refresh = _issue_refresh_token(db, user.id, request)
    web = _is_web_client(request) or data is None
    if web:
        _set_refresh_cookie(response, new_refresh)

    access_token = create_access_token(
        data={"sub": str(user.id)},
        expires_delta=timedelta(minutes=settings.access_token_expire_minutes),
    )
    return Token(
        access_token=access_token,
        expires_in=settings.access_token_expire_minutes * 60,
        refresh_token=None if web else new_refresh,
        user={
            "id": user.id,
            "username": user.username,
            "email": user.email,
            "profile_picture": user.profile_picture,
        },
    )


@router.post("/logout", status_code=status.HTTP_204_NO_CONTENT)
def logout(
    request: Request,
    response: Response,
    data: Optional[RefreshRequest] = None,
    db: Session = Depends(get_db),
):
    """Revoke the current refresh token and clear the web cookie."""
    raw = (data.refresh_token if data else None) or request.cookies.get(REFRESH_COOKIE)
    if raw:
        stored = (
            db.query(RefreshToken)
            .filter(RefreshToken.token_hash == hash_token(raw))
            .first()
        )
        if stored:
            stored.revoked = True
            db.commit()
    response.delete_cookie(REFRESH_COOKIE, path="/api/auth")
    response.status_code = status.HTTP_204_NO_CONTENT
    return response


def _deliver_password_reset_email(to_email: str, username: str, reset_url: str) -> None:
    """Send a reset email; failures are logged without revealing account state."""
    try:
        send_email(
            to=to_email,
            subject=reset_email_subject(),
            text=reset_email_body(username).replace("{link}", reset_url),
            html=reset_email_html(username, reset_url),
        )
    except EmailNotConfiguredError:
        logger.warning("Password reset requested but email delivery is not configured")
    except EmailDeliveryError as exc:
        logger.error("Password reset email delivery failed: %s", exc)


@router.post("/forgot-password", response_model=ForgotPasswordResponse)
def forgot_password(
    data: ForgotPasswordRequest,
    request: Request,
    background_tasks: BackgroundTasks,
    db: Session = Depends(get_db),
):
    """
    Email a single-use password reset link if the account exists.

    The response is always the same so callers cannot enumerate accounts.
    """
    ip = _client_ip(request)
    email = str(data.email).strip().lower()
    if not _forgot_ip_limiter.allow(ip) or not _forgot_email_limiter.allow(email):
        raise HTTPException(
            status_code=status.HTTP_429_TOO_MANY_REQUESTS,
            detail="Demasiadas solicitudes. Inténtalo de nuevo más tarde.",
        )

    user = db.query(User).filter(func.lower(User.email) == email).first()
    if user:
        _, _, reset_path = issue_reset_token(db, user, None)
        background_tasks.add_task(
            _deliver_password_reset_email,
            user.email,
            user.username,
            reset_url_for(reset_path),
        )

    return ForgotPasswordResponse()


@router.post("/reset-password", response_model=PasswordResetResponse)
def reset_password(data: PasswordResetRequest, request: Request, db: Session = Depends(get_db)):
    """
    Set a new password using a single-use reset token generated by an admin.
    """
    if not _reset_limiter.allow(_client_ip(request)):
        raise HTTPException(
            status_code=status.HTTP_429_TOO_MANY_REQUESTS,
            detail="Too many password reset attempts. Please try again later.",
        )
    reset_token = db.query(PasswordResetToken).filter(
        PasswordResetToken.token_hash == hash_token(data.token)
    ).first()

    if not reset_token or reset_token.used:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Invalid or already used reset link"
        )

    if datetime.utcnow() > reset_token.expires_at:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="This reset link has expired"
        )

    user = db.query(User).filter(User.id == reset_token.user_id).first()
    if not user:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Invalid reset link"
        )

    now = datetime.utcnow()
    claimed = (
        db.query(PasswordResetToken)
        .filter(
            PasswordResetToken.id == reset_token.id,
            PasswordResetToken.used == False,  # noqa: E712
            PasswordResetToken.expires_at >= now,
        )
        .update({"used": True, "used_at": now}, synchronize_session=False)
    )
    if claimed != 1:
        db.rollback()
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Invalid or already used reset link"
        )

    user.password_hash = get_password_hash(data.new_password)
    # Invalidate any JWT and refresh token issued before this change
    user.password_changed_at = now
    db.query(RefreshToken).filter(
        RefreshToken.user_id == user.id,
        RefreshToken.revoked == False,  # noqa: E712
    ).update({"revoked": True}, synchronize_session=False)

    db.commit()

    return PasswordResetResponse()


@router.get("/me", response_model=UserResponse)
def get_profile(current_user: User = Depends(get_current_user)):
    """
    Get current user's profile.
    """
    return current_user


@router.patch("/me", response_model=UserResponse)
def update_profile(
    user_data: UserUpdate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    """
    Update current user's profile.
    """
    # Check for unique constraints if updating
    if user_data.email and user_data.email != current_user.email:
        existing = db.query(User).filter(User.email == user_data.email).first()
        if existing:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Email already registered"
            )
    
    if user_data.username and user_data.username != current_user.username:
        existing = db.query(User).filter(User.username == user_data.username).first()
        if existing:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Username already taken"
            )
    
    # Update fields
    update_data = user_data.model_dump(exclude_unset=True)
    # current_password is only used for verification, never stored.
    current_password = update_data.pop("current_password", None)
    
    if "password" in update_data:
        # Changing the password requires the current one.
        if not current_password or not verify_password(current_password, current_user.password_hash):
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Current password is required and must be correct"
            )
        update_data["password_hash"] = get_password_hash(update_data.pop("password"))
        # Invalidate all JWTs and refresh tokens issued before this change.
        current_user.password_changed_at = datetime.utcnow()
        db.query(RefreshToken).filter(
            RefreshToken.user_id == current_user.id,
            RefreshToken.revoked == False,  # noqa: E712
        ).update({"revoked": True}, synchronize_session=False)
    
    for field, value in update_data.items():
        setattr(current_user, field, value)
    
    db.commit()
    db.refresh(current_user)
    safe_sync_user_achievements(db, current_user.id, scope="profile")
    
    return current_user


@router.post("/me/picture", response_model=UserResponse)
def upload_profile_picture(
    file: UploadFile = File(...),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    """
    Upload a profile picture.
    """
    # Read with a hard size cap to avoid memory exhaustion.
    content = file.file.read(settings.max_file_size + 1)
    if len(content) > settings.max_file_size:
        raise HTTPException(
            status_code=status.HTTP_413_REQUEST_ENTITY_TOO_LARGE,
            detail=f"File too large (max {settings.max_file_size} bytes)"
        )
    if not content:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Empty file"
        )

    # Determine the real type from the file contents, never from the client.
    detected_type = detect_image_type(content)
    if detected_type is None:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="File must be a valid image (JPEG, PNG, GIF, or WebP)"
        )

    # The declared type must match the actual content type.
    if file.content_type != detected_type:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="File content does not match its declared type"
        )

    # Create directory if it doesn't exist
    os.makedirs(PROFILE_PICS_DIR, exist_ok=True)

    # Extension is derived from the detected type, never from the filename.
    ext = _ALLOWED_IMAGE_TYPES[detected_type]
    filename = f"{current_user.id}_{uuid.uuid4().hex}.{ext}"
    filepath = os.path.join(PROFILE_PICS_DIR, filename)
    
    # Delete old profile picture if exists
    if current_user.profile_picture:
        old_path = os.path.join(PROFILE_PICS_DIR, os.path.basename(current_user.profile_picture))
        if os.path.exists(old_path):
            os.remove(old_path)
    
    # Save new file
    with open(filepath, "wb") as f:
        f.write(content)
    
    # Update user
    current_user.profile_picture = f"/data/uploads/profiles/{filename}"
    db.commit()
    db.refresh(current_user)
    safe_sync_user_achievements(db, current_user.id, scope="profile")
    
    return current_user


@router.delete("/me/picture", response_model=UserResponse)
def delete_profile_picture(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    """
    Delete profile picture.
    """
    if current_user.profile_picture:
        # Delete file
        filepath = os.path.join(PROFILE_PICS_DIR, os.path.basename(current_user.profile_picture))
        if os.path.exists(filepath):
            os.remove(filepath)
        
        # Clear from database
        current_user.profile_picture = None
        db.commit()
        db.refresh(current_user)
    
    return current_user


@router.delete("/me", status_code=status.HTTP_204_NO_CONTENT)
def delete_account(
    data: DeleteAccountRequest,
    response: Response,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Hard-delete the account after re-authentication and typed confirmation."""
    if not verify_password(data.password, current_user.password_hash):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="La contraseña no es correcta",
        )
    if data.confirmation.strip().upper() != "ELIMINAR":
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail='Escribe "ELIMINAR" para confirmar',
        )

    user_id = current_user.id

    db.query(RefreshToken).filter(RefreshToken.user_id == user_id).delete()
    db.query(UserAchievement).filter(UserAchievement.user_id == user_id).delete()
    db.query(Friendship).filter(
        (Friendship.user_id == user_id) | (Friendship.friend_id == user_id)
    ).delete(synchronize_session=False)
    db.query(PushSubscription).filter(PushSubscription.user_id == user_id).delete()
    db.query(StravaConnection).filter(StravaConnection.user_id == user_id).delete()
    db.query(PasswordResetToken).filter(
        (PasswordResetToken.user_id == user_id)
        | (PasswordResetToken.created_by_user_id == user_id)
    ).delete(synchronize_session=False)
    db.query(Invitation).filter(
        (Invitation.created_by_user_id == user_id)
        | (Invitation.used_by_user_id == user_id)
    ).delete(synchronize_session=False)

    if current_user.profile_picture:
        old_path = os.path.join(
            PROFILE_PICS_DIR,
            os.path.basename(current_user.profile_picture),
        )
        if os.path.exists(old_path):
            os.remove(old_path)

    for session in list(current_user.sessions):
        db.delete(session)
    db.delete(current_user)
    db.commit()

    response.delete_cookie(REFRESH_COOKIE, path="/api/auth")
    response.status_code = status.HTTP_204_NO_CONTENT
    return response
