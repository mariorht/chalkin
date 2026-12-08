"""
Gym model - climbing gyms/rocódromos.
"""
from datetime import datetime
from sqlalchemy import Boolean, Column, Integer, String, DateTime, Float, Enum
from sqlalchemy.orm import relationship
import enum

from app.db.base import Base


class GradingSystemType(str, enum.Enum):
    """Types of grading systems used by gyms."""
    COLORS = "colors"          # Colores sin escala definida
    V_SCALE = "v-scale"        # V0, V1, V2... (Hueco scale)
    FONT_SCALE = "font-scale"  # 6A, 6B, 7A... (Fontainebleau)
    CIRCUIT = "circuit"        # Circuitos numerados
    CUSTOM = "custom"          # Sistema personalizado


class Gym(Base):
    """Climbing gym entity."""
    
    __tablename__ = "gyms"
    
    id = Column(Integer, primary_key=True, index=True)
    name = Column(String(100), nullable=False, index=True)
    
    # Location
    location = Column(String(255), nullable=True)  # Address or description
    latitude = Column(Float, nullable=True)
    longitude = Column(Float, nullable=True)
    
    # Grading system
    grading_system_type = Column(
        Enum(GradingSystemType),
        default=GradingSystemType.COLORS,
        nullable=False
    )

    # Does the gym have rope climbing (top rope / lead)? Boulder-only gyms
    # leave it false; the rope grade scale is created separately.
    has_rope = Column(Boolean, default=False, nullable=False)

    # Verification: while a gym is unverified any authenticated user may fix
    # its data. Once an admin verifies it, only admins can edit it.
    is_verified = Column(Boolean, default=False, nullable=False, index=True)
    verified_at = Column(DateTime, nullable=True)
    
    # Metadata
    created_at = Column(DateTime, default=datetime.utcnow)
    updated_at = Column(DateTime, default=datetime.utcnow, onupdate=datetime.utcnow)
    
    # Relationships
    home_users = relationship("User", back_populates="home_gym")
    grades = relationship("Grade", back_populates="gym", cascade="all, delete-orphan")
    boards = relationship("GymBoard", back_populates="gym", cascade="all, delete-orphan")
    sessions = relationship("Session", back_populates="gym", cascade="all, delete-orphan")
    competitions = relationship("Competition", back_populates="gym", cascade="all, delete-orphan")
    
    def __repr__(self):
        return f"<Gym {self.name}>"
