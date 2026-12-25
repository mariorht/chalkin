"""
Chalkin - Boulder Climbing Tracker API
Track your climbing sessions, log ascents, and monitor progress.
"""
import os
from fastapi import FastAPI, Request
from fastapi.responses import FileResponse, Response, JSONResponse
from fastapi.staticfiles import StaticFiles
from fastapi.middleware.cors import CORSMiddleware

from app.core.config import settings

# Import routers
from app.routers.auth import router as auth_router
from app.routers.gyms import router as gyms_router
from app.routers.grades import router as grades_router
from app.routers.sessions import router as sessions_router
from app.routers.ascents import router as ascents_router
from app.routers.stats import router as stats_router
from app.routers.sync import router as sync_router
from app.routers.social import router as social_router
# DESACTIVADO: notificaciones push no se usan de momento (ver /sw.js).
# from app.routers.notifications import router as notifications_router
from app.routers.strava import router as strava_router
from app.routers.invitations import router as invitations_router
from app.routers.admin import router as admin_router
from app.routers.competitions import router as competitions_router
from app.routers.workouts import router as workouts_router
from app.routers.achievements import router as achievements_router

# Create FastAPI app
# La documentacion interactiva (Swagger/ReDoc/esquema OpenAPI) solo se expone
# en desarrollo. En produccion (DEBUG=false) no se publica el esquema de la API.
app = FastAPI(
    title=settings.app_name,
    version=settings.app_version,
    description="API for tracking boulder climbing sessions and progress",
    docs_url="/docs" if settings.debug else None,
    redoc_url="/redoc" if settings.debug else None,
    openapi_url="/openapi.json" if settings.debug else None,
)

# CORS middleware for frontend
# Only the configured origins are allowed (same-origin requests need no CORS).
allowed_origins = [o.strip() for o in settings.cors_origins.split(",") if o.strip()]
app.add_middleware(
    CORSMiddleware,
    allow_origins=allowed_origins,
    allow_credentials=False,
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.middleware("http")
async def add_security_headers(request: Request, call_next):
    """Add baseline security headers to every response."""
    response = await call_next(request)
    response.headers.setdefault("X-Content-Type-Options", "nosniff")
    response.headers.setdefault("X-Frame-Options", "DENY")
    response.headers.setdefault("Referrer-Policy", "strict-origin-when-cross-origin")
    response.headers.setdefault(
        "Content-Security-Policy",
        "frame-ancestors 'none'; base-uri 'self'; object-src 'none'",
    )
    return response

# Register API routers
app.include_router(auth_router, prefix="/api")
app.include_router(gyms_router, prefix="/api")
app.include_router(grades_router, prefix="/api")
app.include_router(sessions_router, prefix="/api")
app.include_router(ascents_router, prefix="/api")
app.include_router(stats_router, prefix="/api")
app.include_router(sync_router, prefix="/api")
app.include_router(social_router, prefix="/api")
# DESACTIVADO junto con /sw.js y AppShell.setupPush()
# app.include_router(notifications_router, prefix="/api")
app.include_router(strava_router, prefix="/api")
app.include_router(invitations_router, prefix="/api")
app.include_router(admin_router, prefix="/api")
app.include_router(competitions_router, prefix="/api")
app.include_router(workouts_router, prefix="/api")
app.include_router(achievements_router, prefix="/api")

# Set the correct paths for static files and templates
base_dir = os.path.dirname(os.path.abspath(__file__))
static_dir = os.path.join(base_dir, "static")
template_dir = os.path.join(static_dir, "templates")

# Ensure data/uploads directory exists
data_dir = os.path.abspath(settings.data_dir)
uploads_dir = os.path.join(data_dir, "uploads")
profiles_dir = os.path.join(uploads_dir, "profiles")
try:
    os.makedirs(profiles_dir, exist_ok=True)
except PermissionError:
    # Fallback to a directory relative to the app
    uploads_dir = os.path.join(base_dir, "uploads")
    profiles_dir = os.path.join(uploads_dir, "profiles")
    os.makedirs(profiles_dir, exist_ok=True)

# Custom StaticFiles with cache headers
class CachedStaticFiles(StaticFiles):
    def __init__(self, *args, **kwargs):
        self.cache_max_age = kwargs.pop("cache_max_age", 3600)
        super().__init__(*args, **kwargs)

    async def get_response(self, path: str, scope) -> Response:
        response = await super().get_response(path, scope)
        # Add cache headers for icons and other static assets
        if path.startswith("icons/") or path.endswith((".png", ".jpg", ".webp", ".svg", ".ico")):
            response.headers["Cache-Control"] = f"public, max-age={self.cache_max_age}"
        return response

# Serve static files with cache headers
app.mount("/static", CachedStaticFiles(directory=static_dir, cache_max_age=86400), name="static")

# Serve manifest.json at root
@app.get("/manifest.json")
async def serve_manifest():
    manifest_path = os.path.join(static_dir, "manifest.json")
    return FileResponse(manifest_path, media_type="application/manifest+json")

# Android App Links verification.
# The fingerprint is the release signing certificate used for es.chalkin.app.
ANDROID_APP_PACKAGE = "es.chalkin.app"
ANDROID_APP_SHA256 = (
    "57:76:C3:B6:D0:7B:8D:5C:70:AF:07:09:36:61:58:C0:"
    "A4:3D:B2:4E:A5:C7:2B:BB:34:1F:70:DC:8E:8E:52:E3"
)

@app.get("/.well-known/assetlinks.json", include_in_schema=False)
async def serve_assetlinks():
    return JSONResponse(
        [
            {
                "relation": ["delegate_permission/common.handle_all_urls"],
                "target": {
                    "namespace": "android_app",
                    "package_name": ANDROID_APP_PACKAGE,
                    "sha256_cert_fingerprints": [ANDROID_APP_SHA256],
                },
            }
        ],
        media_type="application/json",
    )

# Serve service worker at root scope
# DESACTIVADO: notificaciones push no se usan de momento.
# Descomentar junto con AppShell.setupPush() en static/js/app-shell.js.
# @app.get("/sw.js")
# def serve_sw():
#     return FileResponse(
#         os.path.join(static_dir, "sw.js"),
#         media_type="application/javascript",
#         headers={"Cache-Control": "no-cache"},
#     )

# Serve uploaded files from uploads directory
class NoSniffStaticFiles(StaticFiles):
    """Serve static files while preventing MIME-type sniffing."""

    async def get_response(self, path: str, scope) -> Response:
        response = await super().get_response(path, scope)
        response.headers["X-Content-Type-Options"] = "nosniff"
        return response


try:
    app.mount("/data/uploads", NoSniffStaticFiles(directory=uploads_dir), name="uploads")
except RuntimeError:
    pass  # Directory doesn't exist yet, will be created on first upload


@app.get("/", response_class=FileResponse)
def serve_index():
    """Serve the main web app."""
    return os.path.join(template_dir, "index.html")


@app.get("/login", response_class=FileResponse)
def serve_login():
    """Serve the login page."""
    return os.path.join(template_dir, "login.html")


@app.get("/register", response_class=FileResponse)
def serve_register():
    """Serve the registration page."""
    return os.path.join(template_dir, "register.html")


@app.get("/gyms/new", response_class=FileResponse)
def serve_new_gym():
    """Serve the new gym page."""
    return os.path.join(template_dir, "gym-new.html")


@app.get("/dashboard", response_class=FileResponse)
def serve_dashboard():
    """Serve the dashboard page."""
    return os.path.join(template_dir, "dashboard.html")


@app.get("/sessions/new", response_class=FileResponse)
def serve_new_session():
    """Serve the new session page."""
    return os.path.join(template_dir, "session-new.html")


@app.get("/sessions/{session_id}", response_class=FileResponse)
def serve_session_detail(session_id: int):
    """Serve the session detail page."""
    return os.path.join(template_dir, "session-detail.html")


@app.get("/gyms/edit", response_class=FileResponse)
def serve_gym_edit():
    """Serve the gym edit page."""
    return os.path.join(template_dir, "gym-edit.html")


@app.get("/gyms", response_class=FileResponse)
def serve_gyms_list():
    """Serve the gyms list page."""
    return os.path.join(template_dir, "gyms.html")


@app.get("/sessions", response_class=FileResponse)
def serve_sessions_list():
    """Serve the sessions list page."""
    return os.path.join(template_dir, "sessions.html")


@app.get("/friends", response_class=FileResponse)
def serve_friends():
    """Serve the friends page."""
    return os.path.join(template_dir, "friends.html")


@app.get("/feed", response_class=FileResponse)
def serve_feed():
    """Serve the activity feed page."""
    return os.path.join(template_dir, "feed.html")


@app.get("/stats", response_class=FileResponse)
def serve_stats():
    """Serve the statistics page."""
    return os.path.join(template_dir, "stats.html")


@app.get("/wrapped", response_class=FileResponse)
def serve_wrapped():
    """Serve the annual Chalkin Wrapped page."""
    return os.path.join(template_dir, "wrapped.html")


@app.get("/competitions", response_class=FileResponse)
def serve_competitions():
    """Serve the competitions (league) page."""
    return os.path.join(template_dir, "competitions.html")


@app.get("/competitions/{competition_id}", response_class=FileResponse)
def serve_competition_detail(competition_id: int):
    """Serve the competition detail page (tagging + leaderboard)."""
    return os.path.join(template_dir, "competition-detail.html")


@app.get("/profile", response_class=FileResponse)
def serve_profile():
    """Serve the profile edit page."""
    return os.path.join(template_dir, "profile.html")


@app.get("/support", response_class=FileResponse)
def serve_support():
    """Serve the support page."""
    return os.path.join(template_dir, "support.html")


@app.get("/reset-password", response_class=FileResponse)
def serve_reset_password():
    """Serve the password reset page."""
    return os.path.join(template_dir, "reset-password.html")


@app.get("/admin", response_class=FileResponse)
def serve_admin():
    """Serve the admin panel page (access checked by the API)."""
    return os.path.join(template_dir, "admin.html")


@app.get("/sense", response_class=FileResponse)
def serve_sense():
    """Serve the Chalkin Sense test-lab page (admin-only, checked by the API)."""
    return os.path.join(template_dir, "sense.html")


@app.get("/users", response_class=FileResponse)
def serve_user_profile():
    """Serve the user profile page."""
    return os.path.join(template_dir, "user-profile.html")


@app.get("/achievements", response_class=FileResponse)
def serve_achievements():
    """Serve the user achievements / medals page."""
    return os.path.join(template_dir, "achievements.html")


@app.get("/workouts", response_class=FileResponse)
def serve_workouts_list():
    """Serve the hangboard workouts library."""
    return os.path.join(template_dir, "workouts.html")


@app.get("/workouts/new", response_class=FileResponse)
def serve_new_workout():
    """Serve the workout editor for a new routine."""
    return os.path.join(template_dir, "workout-edit.html")


@app.get("/workouts/edit", response_class=FileResponse)
def serve_edit_workout():
    """Serve the workout editor for an existing routine."""
    return os.path.join(template_dir, "workout-edit.html")


@app.get("/workouts/run", response_class=FileResponse)
def serve_run_workout():
    """Serve the guided workout timer."""
    return os.path.join(template_dir, "workout-run.html")


@app.get("/health")
def health_check():
    """Health check endpoint."""
    return {"status": "healthy", "app": settings.app_name, "version": settings.app_version}


