"""
Batch sync schemas for offline-first clients.

A sync request contains complete sessions created on the device (with their
ascents, exercises and Sense reps) and can also add children to a session that
already exists on the server via ``session_id``.
"""
from datetime import datetime
from typing import List, Optional

from pydantic import BaseModel, Field

from app.schemas.session import SessionCreate
from app.schemas.ascent import AscentCreate
from app.schemas.session_exercise import SessionExerciseCreate
from app.schemas.sense_rep import SenseRepCreate


class SyncAscent(AscentCreate):
    client_uuid: str = Field(..., min_length=1, max_length=36)


class SyncSenseRep(SenseRepCreate):
    client_uuid: str = Field(..., min_length=1, max_length=36)


class SyncExercise(SessionExerciseCreate):
    client_uuid: str = Field(..., min_length=1, max_length=36)
    sense_reps: List[SyncSenseRep] = Field(default_factory=list)


class SyncSession(SessionCreate):
    client_uuid: str = Field(..., min_length=1, max_length=36)
    # Set when adding children to a session created on another device/web.
    session_id: Optional[int] = None
    ascents: List[SyncAscent] = Field(default_factory=list)
    exercises: List[SyncExercise] = Field(default_factory=list)


class SyncRequest(BaseModel):
    sessions: List[SyncSession] = Field(..., max_length=50)


class SyncSessionResult(BaseModel):
    client_uuid: str
    session_id: Optional[int] = None
    status: str  # created | existing | updated | error
    error: Optional[str] = None


class SyncResponse(BaseModel):
    results: List[SyncSessionResult]
    synced_at: datetime
