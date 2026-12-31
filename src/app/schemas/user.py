"""
User schemas for request/response validation.
"""
from datetime import datetime
from typing import Optional
from pydantic import BaseModel, EmailStr, Field, ConfigDict


class UserBase(BaseModel):
    """Base user schema with common fields."""
    username: str = Field(..., min_length=3, max_length=50)
    email: EmailStr


class UserCreate(UserBase):
    """Schema for creating a new user."""
    password: str = Field(..., min_length=8, max_length=100)
    home_gym_id: Optional[int] = None
    invitation_token: Optional[str] = None  # Required for registration


class UserUpdate(BaseModel):
    """Schema for updating user info.

    ``profile_picture`` is intentionally NOT settable here: it is only updated
    through the upload endpoint, so users cannot inject arbitrary URLs/paths.
    """
    username: Optional[str] = Field(None, min_length=3, max_length=50)
    email: Optional[EmailStr] = None
    home_gym_id: Optional[int] = None
    password: Optional[str] = Field(None, min_length=8, max_length=100)
    # Required when changing the password.
    current_password: Optional[str] = Field(None, min_length=1, max_length=100)


class UserResponse(UserBase):
    """Schema for user responses (no password)."""
    id: int
    home_gym_id: Optional[int] = None
    profile_picture: Optional[str] = None
    created_at: datetime
    updated_at: datetime

    model_config = ConfigDict(from_attributes=True)


class UserLogin(BaseModel):
    """Schema for login request."""
    email: EmailStr
    password: str


class TokenUser(BaseModel):
    """User info included in token response."""
    id: int
    username: str
    email: str
    profile_picture: Optional[str] = None

    model_config = ConfigDict(from_attributes=True)


class Token(BaseModel):
    """Schema for JWT token response."""
    access_token: str
    token_type: str = "bearer"
    expires_in: int = 0
    refresh_token: Optional[str] = None
    user: Optional[TokenUser] = None


class RefreshRequest(BaseModel):
    refresh_token: Optional[str] = None


class ForgotPasswordRequest(BaseModel):
    """Request a password reset link by email."""
    email: EmailStr


class ForgotPasswordResponse(BaseModel):
    """Generic response that doesn't reveal whether the email exists."""
    message: str = (
        "Si existe una cuenta con ese correo, recibirás un enlace para "
        "restablecer la contraseña."
    )


class DeleteAccountRequest(BaseModel):
    password: str = Field(..., min_length=1, max_length=100)
    confirmation: str = Field(..., min_length=1, max_length=50)
