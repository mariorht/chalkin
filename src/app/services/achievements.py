"""
Achievement definitions, evaluation, persistence, and response assembly.

All 38 achievements across 8 categories use objective, user-independent
thresholds and can be computed retroactively from existing user data.
Once a (user_id, achievement_key, tier) is unlocked, its row in
``user_achievements`` preserves ``unlocked_at`` permanently.
"""
from __future__ import annotations

from collections import defaultdict
from dataclasses import dataclass
from datetime import date, datetime, time, timedelta
from typing import Dict, List, Optional, Tuple

from sqlalchemy import and_, func, or_
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session as DBSession

from app.models.achievement import UserAchievement
from app.models.ascent import Ascent, AscentStatus
from app.models.board import BoardType, Discipline
from app.models.friendship import Friendship, FriendshipStatus
from app.models.grade import Grade
from app.models.sense_rep import SenseRep
from app.models.session import ActivityType, Session as ClimbingSession
from app.models.session_exercise import SessionExercise
from app.models.user import User
from app.schemas.achievement import (
    AchievementCategoryInfo,
    AchievementItem,
    AchievementTierStatus,
    UnseenAchievementUnlock,
    UnseenAchievementsResponse,
    UserAchievementsResponse,
)


@dataclass(frozen=True)
class CategoryDef:
    id: str
    name: str
    color: str


@dataclass(frozen=True)
class TierDef:
    threshold: int
    pill: str


@dataclass(frozen=True)
class AchievementDef:
    key: str
    category: str
    title: str
    description: str
    icon: str
    kind: str  # "single" | "tiered"
    unit: str  # "sessions" | "sends" | "blocks" | "flashes" | "weeks" | "years" | "days" | "gyms" | "boards" | "seconds" | "reps" | "leagues" | "friends" | "flag"
    tiers: Tuple[TierDef, ...]


CATEGORIES: Tuple[CategoryDef, ...] = (
    CategoryDef("volumen", "Volumen", "#FF6B35"),
    CategoryDef("flashes", "Flashes", "#F5B301"),
    CategoryDef("constancia", "Constancia", "#2EC4B6"),
    CategoryDef("exploracion", "Exploración", "#3B82F6"),
    CategoryDef("disciplinas", "Disciplinas", "#8B5CF6"),
    CategoryDef("entreno", "Entreno y Sense", "#06B6D4"),
    CategoryDef("ligas", "Ligas", "#EF4444"),
    CategoryDef("social", "Social y app", "#EC4899"),
)

CATEGORY_BY_ID: Dict[str, CategoryDef] = {c.id: c for c in CATEGORIES}


ACHIEVEMENTS: Tuple[AchievementDef, ...] = (
    # 1. Volumen (7)
    AchievementDef(
        key="first_session",
        category="volumen",
        title="Primera sesión",
        description="Registra tu primera sesión en Chalkin.",
        icon="carabiner",
        kind="single",
        unit="sessions",
        tiers=(TierDef(1, ""),),
    ),
    AchievementDef(
        key="consistent",
        category="volumen",
        title="Constante",
        description="Acumula sesiones registradas de escalada o entrenamiento.",
        icon="session",
        kind="tiered",
        unit="sessions",
        tiers=(
            TierDef(25, "25"),
            TierDef(100, "100"),
            TierDef(250, "250"),
            TierDef(500, "500"),
        ),
    ),
    AchievementDef(
        key="hands_on_rock",
        category="volumen",
        title="Manos a la roca",
        description="Encadena bloques únicos (flash o send, sin contar repeticiones).",
        icon="holds",
        kind="tiered",
        unit="sends",
        tiers=(
            TierDef(100, "100"),
            TierDef(400, "400"),
            TierDef(1000, "1K"),
            TierDef(2500, "2.5K"),
        ),
    ),
    AchievementDef(
        key="double_digit",
        category="volumen",
        title="Doble dígito",
        description="Logra 10 encadenados únicos en una misma sesión.",
        icon="stack",
        kind="single",
        unit="sends",
        tiers=(TierDef(10, "10"),),
    ),
    AchievementDef(
        key="marathon_session",
        category="volumen",
        title="Sesión maratón",
        description="Registra un gran volumen de bloques en una misma sesión.",
        icon="holds",
        kind="tiered",
        unit="blocks",
        tiers=(
            TierDef(15, "15"),
            TierDef(25, "25"),
            TierDef(35, "35"),
        ),
    ),
    AchievementDef(
        key="intense_week",
        category="volumen",
        title="Semana intensa",
        description="Encadena muchos bloques únicos en una misma semana.",
        icon="trend",
        kind="tiered",
        unit="sends",
        tiers=(
            TierDef(15, "15"),
            TierDef(25, "25"),
            TierDef(40, "40"),
            TierDef(60, "60"),
        ),
    ),
    AchievementDef(
        key="pyramid",
        category="volumen",
        title="Pirámide",
        description="Encadena bloques de un mismo grado en el mismo gimnasio.",
        icon="pyramid",
        kind="tiered",
        unit="sends",
        tiers=(
            TierDef(25, "25"),
            TierDef(75, "75"),
            TierDef(200, "200"),
            TierDef(500, "500"),
        ),
    ),
    # 2. Flashes (3)
    AchievementDef(
        key="first_flash",
        category="flashes",
        title="A la primera",
        description="Consigue tu primer bloque al flash.",
        icon="flash",
        kind="single",
        unit="flashes",
        tiers=(TierDef(1, ""),),
    ),
    AchievementDef(
        key="spark",
        category="flashes",
        title="Centella",
        description="Acumula encadenados al primer pegue.",
        icon="flash",
        kind="tiered",
        unit="flashes",
        tiers=(
            TierDef(50, "50"),
            TierDef(200, "200"),
            TierDef(500, "500"),
            TierDef(1500, "1.5K"),
        ),
    ),
    AchievementDef(
        key="flash_streak",
        category="flashes",
        title="En racha",
        description="Encadena varios flashes en una misma sesión.",
        icon="tripleFlash",
        kind="tiered",
        unit="flashes",
        tiers=(
            TierDef(3, "3"),
            TierDef(6, "6"),
            TierDef(10, "10"),
            TierDef(15, "15"),
        ),
    ),
    # 3. Constancia (6)
    AchievementDef(
        key="warming_up",
        category="constancia",
        title="Calentando",
        description="Mantén actividad durante 4 semanas consecutivas.",
        icon="flame",
        kind="single",
        unit="weeks",
        tiers=(TierDef(4, "4s"),),
    ),
    AchievementDef(
        key="rhythm",
        category="constancia",
        title="Ritmo",
        description="Encadena semanas consecutivas con al menos una sesión.",
        icon="flame",
        kind="tiered",
        unit="weeks",
        tiers=(
            TierDef(8, "8s"),
            TierDef(16, "16s"),
            TierDef(26, "26s"),
            TierDef(52, "52s"),
        ),
    ),
    AchievementDef(
        key="full_year",
        category="constancia",
        title="Año completo",
        description="Entrena en los 12 meses de un mismo año natural.",
        icon="calendar",
        kind="tiered",
        unit="years",
        tiers=(
            TierDef(1, "1a"),
            TierDef(2, "2a"),
            TierDef(3, "3a"),
            TierDef(5, "5a"),
        ),
    ),
    AchievementDef(
        key="comeback",
        category="constancia",
        title="De vuelta",
        description="Vuelve a entrenar tras un parón largo sin actividad.",
        icon="comeback",
        kind="tiered",
        unit="days",
        tiers=(
            TierDef(30, "30d"),
            TierDef(90, "90d"),
        ),
    ),
    AchievementDef(
        key="full_week",
        category="constancia",
        title="Semana completa",
        description="Entrena en 3 días distintos durante una misma semana.",
        icon="session",
        kind="single",
        unit="days",
        tiers=(TierDef(3, "3d"),),
    ),
    AchievementDef(
        key="weekend_warrior",
        category="constancia",
        title="Fin de semana activo",
        description="Registra sesiones en sábado o domingo.",
        icon="calendar",
        kind="tiered",
        unit="sessions",
        tiers=(
            TierDef(10, "10"),
            TierDef(25, "25"),
            TierDef(50, "50"),
            TierDef(100, "100"),
        ),
    ),
    # 4. Exploración (4)
    AchievementDef(
        key="explorer",
        category="exploracion",
        title="Explorador",
        description="Entrena en distintos gimnasios y rocódromos.",
        icon="compass",
        kind="tiered",
        unit="gyms",
        tiers=(
            TierDef(3, "3"),
            TierDef(6, "6"),
            TierDef(12, "12"),
            TierDef(25, "25"),
        ),
    ),
    AchievementDef(
        key="weekly_tourist",
        category="exploracion",
        title="Turista semanal",
        description="Entrena en 2 gimnasios distintos en la misma semana.",
        icon="pin",
        kind="single",
        unit="gyms",
        tiers=(TierDef(2, "2"),),
    ),
    AchievementDef(
        key="like_home",
        category="exploracion",
        title="Como en casa",
        description="Acumula sesiones en un mismo gimnasio.",
        icon="home",
        kind="tiered",
        unit="sessions",
        tiers=(
            TierDef(25, "25"),
            TierDef(100, "100"),
            TierDef(250, "250"),
            TierDef(500, "500"),
        ),
    ),
    AchievementDef(
        key="return_to_origin",
        category="exploracion",
        title="Vuelta al origen",
        description="Regresa a tu primer gimnasio después de entrenar en otro.",
        icon="comeback",
        kind="single",
        unit="flag",
        tiers=(TierDef(1, ""),),
    ),
    # 5. Disciplinas (5)
    AchievementDef(
        key="also_rope",
        category="disciplinas",
        title="También cuerda",
        description="Registra tu primera vía en cuerda.",
        icon="rope",
        kind="single",
        unit="blocks",
        tiers=(TierDef(1, ""),),
    ),
    AchievementDef(
        key="also_board",
        category="disciplinas",
        title="También placa",
        description="Registra tu primer bloque en placa LED.",
        icon="board",
        kind="single",
        unit="blocks",
        tiers=(TierDef(1, ""),),
    ),
    AchievementDef(
        key="know_the_boards",
        category="disciplinas",
        title="Conoce las placas",
        description="Encadena en 3 familias de placa distintas.",
        icon="board",
        kind="single",
        unit="boards",
        tiers=(TierDef(3, "3"),),
    ),
    AchievementDef(
        key="polyvalent",
        category="disciplinas",
        title="Polivalente",
        description="Registra boulder, cuerda y placa en un periodo de 30 días.",
        icon="stack",
        kind="single",
        unit="flag",
        tiers=(TierDef(1, "30d"),),
    ),
    AchievementDef(
        key="train_at_home",
        category="disciplinas",
        title="Entrena en casa",
        description="Completa sesiones de entrenamiento en casa.",
        icon="home",
        kind="tiered",
        unit="sessions",
        tiers=(
            TierDef(1, "1"),
            TierDef(15, "15"),
            TierDef(50, "50"),
            TierDef(150, "150"),
        ),
    ),
    # 6. Entreno y Sense (6)
    AchievementDef(
        key="first_routine",
        category="entreno",
        title="Primera rutina",
        description="Completa tu primera sesión con ejercicios o rutina.",
        icon="hangboard",
        kind="single",
        unit="sessions",
        tiers=(TierDef(1, ""),),
    ),
    AchievementDef(
        key="routine_regular",
        category="entreno",
        title="Rutinario",
        description="Acumula sesiones con entrenamiento complementario.",
        icon="hangboard",
        kind="tiered",
        unit="sessions",
        tiers=(
            TierDef(10, "10"),
            TierDef(50, "50"),
            TierDef(150, "150"),
            TierDef(300, "300"),
        ),
    ),
    AchievementDef(
        key="accumulated_work",
        category="entreno",
        title="Trabajo acumulado",
        description="Acumula horas netas de trabajo en ejercicios con temporizador.",
        icon="timer",
        kind="tiered",
        unit="seconds",
        tiers=(
            TierDef(3600, "1h"),
            TierDef(18000, "5h"),
            TierDef(54000, "15h"),
            TierDef(108000, "30h"),
        ),
    ),
    AchievementDef(
        key="first_sense_rep",
        category="entreno",
        title="Primera rep",
        description="Captura tu primera repetición con Chalkin Sense.",
        icon="sense",
        kind="single",
        unit="reps",
        tiers=(TierDef(1, "1"),),
    ),
    AchievementDef(
        key="fine_sensor",
        category="entreno",
        title="Sensor fino",
        description="Acumula repeticiones capturadas con Chalkin Sense.",
        icon="sense",
        kind="tiered",
        unit="reps",
        tiers=(
            TierDef(100, "100"),
            TierDef(500, "500"),
            TierDef(2000, "2K"),
            TierDef(5000, "5K"),
        ),
    ),
    AchievementDef(
        key="complete_session",
        category="entreno",
        title="Sesión completa",
        description="Combina escalada y entrenamiento complementario en la misma sesión.",
        icon="session",
        kind="single",
        unit="sessions",
        tiers=(TierDef(1, ""),),
    ),
    # 7. Ligas (4)
    AchievementDef(
        key="first_league_point",
        category="ligas",
        title="Primer punto",
        description="Encadena tu primer bloque puntuable de liga.",
        icon="trophy",
        kind="single",
        unit="blocks",
        tiers=(TierDef(1, ""),),
    ),
    AchievementDef(
        key="league_week",
        category="ligas",
        title="Semana de liga",
        description="Encadena 5 bloques de liga en una misma semana.",
        icon="trophy",
        kind="single",
        unit="blocks",
        tiers=(TierDef(5, "5"),),
    ),
    AchievementDef(
        key="league_regular",
        category="ligas",
        title="Liguero",
        description="Participa en semanas distintas de liga.",
        icon="calendar",
        kind="tiered",
        unit="weeks",
        tiers=(
            TierDef(4, "4s"),
            TierDef(12, "12s"),
            TierDef(26, "26s"),
            TierDef(52, "52s"),
        ),
    ),
    AchievementDef(
        key="league_veteran",
        category="ligas",
        title="Veterano de liga",
        description="Participa en competiciones de liga diferentes.",
        icon="trophy",
        kind="tiered",
        unit="leagues",
        tiers=(
            TierDef(2, "2"),
            TierDef(4, "4"),
            TierDef(8, "8"),
            TierDef(12, "12"),
        ),
    ),
    # 8. Social y app (3)
    AchievementDef(
        key="profile_ready",
        category="social",
        title="Perfil listo",
        description="Configura tu foto de perfil y tu gimnasio habitual.",
        icon="profile",
        kind="single",
        unit="flag",
        tiers=(TierDef(1, ""),),
    ),
    AchievementDef(
        key="rope_team",
        category="social",
        title="Cordada",
        description="Añade amigos en Chalkin.",
        icon="friends",
        kind="tiered",
        unit="friends",
        tiers=(
            TierDef(1, "1"),
            TierDef(5, "5"),
            TierDef(15, "15"),
            TierDef(30, "30"),
        ),
    ),
    AchievementDef(
        key="chalkin_anniversary",
        category="social",
        title="Aniversario Chalkin",
        description="Años cumplidos desde tu primera sesión registrada.",
        icon="carabiner",
        kind="tiered",
        unit="years",
        tiers=(
            TierDef(1, "1a"),
            TierDef(2, "2a"),
            TierDef(3, "3a"),
            TierDef(5, "5a"),
        ),
    ),
)

ACHIEVEMENT_BY_KEY: Dict[str, AchievementDef] = {a.key: a for a in ACHIEVEMENTS}


def _session_dt_parts(sess_date: date, started_at: Optional[datetime]) -> datetime:
    """Representative timestamp anchored to the session's climbing date."""
    if started_at and started_at.date() == sess_date:
        return started_at
    if started_at:
        return datetime.combine(sess_date, started_at.time())
    return datetime.combine(sess_date, time(12, 0))


def _ascent_dt_parts(
    created_at: Optional[datetime], sess_date: date, started_at: Optional[datetime]
) -> datetime:
    if created_at and created_at.date() == sess_date:
        return created_at
    return _session_dt_parts(sess_date, started_at)


def _iso_week(d: date) -> Tuple[int, int]:
    y, w, _ = d.isocalendar()
    return (y, w)


def _next_iso_week(yw: Tuple[int, int]) -> Tuple[int, int]:
    y, w = yw
    nxt = date.fromisocalendar(y, w, 1) + timedelta(days=7)
    return _iso_week(nxt)


def _add_years(d: date, years: int) -> date:
    try:
        return d.replace(year=d.year + years)
    except ValueError:
        # Feb 29 -> Feb 28 on non-leap target year
        return d.replace(year=d.year + years, day=28)


def _format_duration_short(seconds: int) -> str:
    if seconds >= 3600:
        hours = seconds // 3600
        mins = (seconds % 3600) // 60
        return f"{hours}h {mins}m" if mins else f"{hours}h"
    mins = seconds // 60
    return f"{mins} min"


def _format_progress(defn: AchievementDef, current: int, next_threshold: Optional[int], unlocked_tier: int) -> str:
    if next_threshold is None:
        return "Completado"
    if defn.unit == "seconds":
        return f"{_format_duration_short(current)} / {_format_duration_short(next_threshold)}"
    if defn.unit == "flag":
        return "Conseguido" if unlocked_tier > 0 else "Pendiente"
    unit_labels = {
        "sessions": "sesiones",
        "sends": "encadenados",
        "blocks": "bloques",
        "flashes": "flashes",
        "weeks": "semanas",
        "years": "años",
        "days": "días",
        "gyms": "gimnasios",
        "boards": "placas",
        "reps": "reps",
        "leagues": "ligas",
        "friends": "amigos",
    }
    label = unit_labels.get(defn.unit, "")
    return f"{current} / {next_threshold} {label}".strip()


def _evaluate_metrics(
    db: DBSession,
    user: User,
    today: Optional[date] = None,
    scope: str = "full",
) -> Tuple[Dict[str, int], Dict[Tuple[str, int], datetime]]:
    """
    Evaluate achievements from raw user data using lightweight column-only
    projections (no full ORM object hydration).

    ``scope`` limits queries to only what a given write event could affect:
      - ``"profile"``: only profile_ready (0 extra queries)
      - ``"social"``: only rope_team (1 indexed friendships query)
      - ``"sense"``: only first_sense_rep & fine_sensor (1 indexed sense query)
      - ``"anniversary"``: only chalkin_anniversary (1 MIN(date) query)
      - ``"session"``: session-level achievements (1 lightweight sessions query)
      - ``"exercise"``: exercise/combo achievements
      - ``"ascent"``: ascent/session-ascent/league/discipline achievements
      - ``"full"``: all 38 achievements (for /me, /users/{id}, sync, backfill)
    """
    today = today or date.today()
    current_values: Dict[str, int] = {a.key: 0 for a in ACHIEVEMENTS}
    earned: Dict[Tuple[str, int], datetime] = {}

    def record_threshold(key: str, val: int, when: datetime) -> None:
        defn = ACHIEVEMENT_BY_KEY[key]
        for idx, t in enumerate(defn.tiers, start=1):
            if val >= t.threshold and (key, idx) not in earned:
                earned[(key, idx)] = when

    # Fast single-domain scopes (sub-millisecond)
    if scope == "profile":
        profile_ready = 1 if (bool(user.profile_picture) and user.home_gym_id is not None) else 0
        current_values["profile_ready"] = profile_ready
        if profile_ready:
            record_threshold("profile_ready", 1, user.updated_at or datetime.utcnow())
        return current_values, earned

    if scope == "social":
        friend_rows = (
            db.query(Friendship.updated_at, Friendship.created_at)
            .filter(
                or_(Friendship.user_id == user.id, Friendship.friend_id == user.id),
                Friendship.status == FriendshipStatus.ACCEPTED,
            )
            .order_by(Friendship.updated_at.asc(), Friendship.created_at.asc(), Friendship.id.asc())
            .all()
        )
        accepted_friends = 0
        for f_upd, f_crt in friend_rows:
            accepted_friends += 1
            record_threshold("rope_team", accepted_friends, f_upd or f_crt or datetime.utcnow())
        current_values["rope_team"] = accepted_friends
        return current_values, earned

    if scope == "sense":
        sense_rows = (
            db.query(SenseRep.measured_at, SenseRep.created_at)
            .join(ClimbingSession, SenseRep.session_id == ClimbingSession.id)
            .filter(ClimbingSession.user_id == user.id, SenseRep.source == "sense")
            .order_by(SenseRep.measured_at.asc(), SenseRep.id.asc())
            .all()
        )
        total_sense_reps = 0
        for r_meas, r_crt in sense_rows:
            total_sense_reps += 1
            rdt = r_meas or r_crt or datetime.utcnow()
            record_threshold("first_sense_rep", total_sense_reps, rdt)
            record_threshold("fine_sensor", total_sense_reps, rdt)
        current_values["first_sense_rep"] = total_sense_reps
        current_values["fine_sensor"] = total_sense_reps
        return current_values, earned

    if scope == "anniversary":
        first_date = (
            db.query(func.min(ClimbingSession.date))
            .filter(ClimbingSession.user_id == user.id)
            .scalar()
        )
        anniversary_years = 0
        if first_date is not None:
            for yr in (1, 2, 3, 5):
                anniv_date = _add_years(first_date, yr)
                if today >= anniv_date:
                    anniversary_years = yr
                    record_threshold(
                        "chalkin_anniversary",
                        yr,
                        datetime.combine(anniv_date, time(0, 0)),
                    )
        current_values["chalkin_anniversary"] = anniversary_years
        return current_values, earned

    need_ascents = scope in ("full", "ascent")
    need_exercises = scope in ("full", "exercise")
    need_sense = scope == "full"
    need_social = scope == "full"
    need_profile = scope == "full"

    # Lightweight column projection for sessions
    session_rows = (
        db.query(
            ClimbingSession.id,
            ClimbingSession.gym_id,
            ClimbingSession.activity_type,
            ClimbingSession.date,
            ClimbingSession.started_at,
        )
        .filter(ClimbingSession.user_id == user.id)
        .order_by(ClimbingSession.date.asc(), ClimbingSession.started_at.asc(), ClimbingSession.id.asc())
        .all()
    )
    # Map session_id -> (gym_id, activity_type, date, started_at, sdt)
    session_meta: Dict[int, Tuple[Optional[int], ActivityType, date, Optional[datetime], datetime]] = {}
    session_ids: List[int] = []
    for sid, gym_id, act_type, sdate, sstart in session_rows:
        session_ids.append(sid)
        session_meta[sid] = (gym_id, act_type, sdate, sstart, _session_dt_parts(sdate, sstart))

    # Load ascents (only needed columns)
    ascent_rows: List[Tuple] = []
    if need_ascents and session_ids:
        raw_ascents = (
            db.query(
                Ascent.id,
                Ascent.session_id,
                Ascent.grade_id,
                Ascent.status,
                Ascent.board_type,
                Ascent.competition_id,
                Ascent.created_at,
                Grade.discipline,
                Grade.board_type,
            )
            .join(ClimbingSession, Ascent.session_id == ClimbingSession.id)
            .join(Grade, Ascent.grade_id == Grade.id)
            .filter(ClimbingSession.user_id == user.id)
            .all()
        )
        ascent_rows = sorted(
            raw_ascents,
            key=lambda r: (
                session_meta[r[1]][2],
                _ascent_dt_parts(r[6], session_meta[r[1]][2], session_meta[r[1]][3]),
                r[0],
            ),
        )

    # Load exercises (only needed columns; JOIN instead of IN(session_ids) avoids SQLite bind limit)
    exercise_rows: List[Tuple] = []
    if need_exercises and session_ids:
        raw_ex = (
            db.query(
                SessionExercise.id,
                SessionExercise.session_id,
                SessionExercise.actual_work_seconds,
                SessionExercise.created_at,
            )
            .join(ClimbingSession, SessionExercise.session_id == ClimbingSession.id)
            .filter(ClimbingSession.user_id == user.id)
            .all()
        )
        exercise_rows = sorted(
            raw_ex,
            key=lambda r: (
                session_meta[r[1]][2],
                r[3] or session_meta[r[1]][4],
                r[0],
            ),
        )

    # For complete_session in narrow scopes ("ascent" or "exercise"), fetch only
    # the lightweight set of session_ids that have rows in the counterpart table.
    sessions_with_ascents: set[int] = set()
    sessions_with_exercises: set[int] = set()
    if need_ascents:
        sessions_with_ascents = {r[1] for r in ascent_rows}
    elif scope == "exercise" and session_ids:
        sessions_with_ascents = {
            r[0]
            for r in db.query(Ascent.session_id)
            .join(ClimbingSession, Ascent.session_id == ClimbingSession.id)
            .filter(ClimbingSession.user_id == user.id)
            .distinct()
            .all()
        }

    if need_exercises:
        sessions_with_exercises = {r[1] for r in exercise_rows}
    elif scope == "ascent" and session_ids:
        sessions_with_exercises = {
            r[0]
            for r in db.query(SessionExercise.session_id)
            .join(ClimbingSession, SessionExercise.session_id == ClimbingSession.id)
            .filter(ClimbingSession.user_id == user.id)
            .distinct()
            .all()
        }

    # Pre-group per-session counts for ascents
    session_ascent_counts: Dict[int, List[int]] = defaultdict(lambda: [0, 0, 0])  # [blocks, sends, flashes]
    for r in ascent_rows:
        cnt = session_ascent_counts[r[1]]
        cnt[0] += 1
        st = r[3]
        if st in (AscentStatus.FLASH, AscentStatus.SEND):
            cnt[1] += 1
        if st == AscentStatus.FLASH:
            cnt[2] += 1

    # --- 1. Session-based chronological pass ---
    total_sessions = 0
    weekend_sessions = 0
    home_sessions = 0
    routine_sessions = 0
    complete_sessions = 0
    max_sends_in_session = 0
    max_blocks_in_session = 0
    max_flashes_in_session = 0
    max_gap_days = 0
    max_days_in_week = 0
    max_gyms_in_week = 0
    max_sessions_same_gym = 0

    seen_gyms: set[int] = set()
    gym_session_counts: Dict[int, int] = defaultdict(int)
    first_gym_id: Optional[int] = None
    visited_other_gym = False
    returned_to_origin = False

    week_first_dt: Dict[Tuple[int, int], datetime] = {}
    days_by_week: Dict[Tuple[int, int], set[date]] = defaultdict(set)
    gyms_by_week: Dict[Tuple[int, int], set[int]] = defaultdict(set)
    months_by_year: Dict[int, set[int]] = defaultdict(set)
    completed_years: set[int] = set()

    prev_session_date: Optional[date] = None
    do_session_metrics = scope in ("full", "session")

    for sid in session_ids:
        gym_id, act_type, sdate, _, sdt = session_meta[sid]

        if do_session_metrics:
            total_sessions += 1
            record_threshold("first_session", total_sessions, sdt)
            record_threshold("consistent", total_sessions, sdt)

            if sdate.weekday() in (5, 6):
                weekend_sessions += 1
                record_threshold("weekend_warrior", weekend_sessions, sdt)

            if act_type == ActivityType.HOME:
                home_sessions += 1
                record_threshold("train_at_home", home_sessions, sdt)

            if prev_session_date is not None:
                gap = (sdate - prev_session_date).days
                if gap > max_gap_days:
                    max_gap_days = gap
                if gap >= 30:
                    record_threshold("comeback", gap, sdt)
            prev_session_date = sdate

            wk = _iso_week(sdate)
            if wk not in week_first_dt:
                week_first_dt[wk] = sdt
            days_by_week[wk].add(sdate)
            if len(days_by_week[wk]) > max_days_in_week:
                max_days_in_week = len(days_by_week[wk])
            record_threshold("full_week", len(days_by_week[wk]), sdt)

            months_by_year[sdate.year].add(sdate.month)
            if len(months_by_year[sdate.year]) == 12 and sdate.year not in completed_years:
                completed_years.add(sdate.year)
                record_threshold("full_year", len(completed_years), sdt)

            if gym_id is not None:
                if first_gym_id is None:
                    first_gym_id = gym_id
                elif gym_id != first_gym_id:
                    visited_other_gym = True
                elif visited_other_gym and not returned_to_origin:
                    returned_to_origin = True
                    record_threshold("return_to_origin", 1, sdt)

                if gym_id not in seen_gyms:
                    seen_gyms.add(gym_id)
                    record_threshold("explorer", len(seen_gyms), sdt)

                gym_session_counts[gym_id] += 1
                if gym_session_counts[gym_id] > max_sessions_same_gym:
                    max_sessions_same_gym = gym_session_counts[gym_id]
                record_threshold("like_home", gym_session_counts[gym_id], sdt)

                gyms_by_week[wk].add(gym_id)
                if len(gyms_by_week[wk]) > max_gyms_in_week:
                    max_gyms_in_week = len(gyms_by_week[wk])
                record_threshold("weekly_tourist", len(gyms_by_week[wk]), sdt)

        if need_ascents and sid in session_ascent_counts:
            s_blocks, s_sends, s_flashes = session_ascent_counts[sid]
            if s_sends > max_sends_in_session:
                max_sends_in_session = s_sends
            record_threshold("double_digit", s_sends, sdt)

            if s_blocks > max_blocks_in_session:
                max_blocks_in_session = s_blocks
            record_threshold("marathon_session", s_blocks, sdt)

            if s_flashes > max_flashes_in_session:
                max_flashes_in_session = s_flashes
            record_threshold("flash_streak", s_flashes, sdt)

        if need_exercises and sid in sessions_with_exercises:
            routine_sessions += 1
            record_threshold("first_routine", routine_sessions, sdt)
            record_threshold("routine_regular", routine_sessions, sdt)

        if (need_ascents or need_exercises) and sid in sessions_with_ascents and sid in sessions_with_exercises:
            complete_sessions += 1
            record_threshold("complete_session", complete_sessions, sdt)

    max_streak = 0
    if do_session_metrics:
        sorted_weeks = sorted(week_first_dt.keys())
        cur_streak = 0
        prev_wk: Optional[Tuple[int, int]] = None
        for wk in sorted_weeks:
            if prev_wk is not None and _next_iso_week(prev_wk) == wk:
                cur_streak += 1
            else:
                cur_streak = 1
            if cur_streak > max_streak:
                max_streak = cur_streak
            record_threshold("warming_up", cur_streak, week_first_dt[wk])
            record_threshold("rhythm", cur_streak, week_first_dt[wk])
            prev_wk = wk

    # --- 2. Ascent-based chronological pass ---
    total_sends = 0
    total_flashes = 0
    sends_by_week: Dict[Tuple[int, int], int] = defaultdict(int)
    max_sends_in_week = 0
    sends_by_grade: Dict[int, int] = defaultdict(int)
    max_sends_same_grade = 0

    rope_count = 0
    board_count = 0
    board_families: set[BoardType] = set()
    last_disc_date: Dict[Discipline, date] = {}
    polyvalent_done = False

    league_points = 0
    league_week_sends: Dict[Tuple[int, Tuple[int, int]], int] = defaultdict(int)
    max_league_week_sends = 0
    seen_league_weeks: set[Tuple[int, Tuple[int, int]]] = set()
    seen_league_comps: set[int] = set()

    for (
        _aid,
        sid,
        grade_id,
        astatus,
        a_board_type,
        comp_id,
        a_created,
        g_disc,
        g_board_type,
    ) in ascent_rows:
        _, _, sdate, sstart, _ = session_meta[sid]
        adt = _ascent_dt_parts(a_created, sdate, sstart)
        is_send = astatus in (AscentStatus.FLASH, AscentStatus.SEND)
        is_flash = astatus == AscentStatus.FLASH

        disc = g_disc or Discipline.BOULDER
        if a_board_type is not None:
            disc = Discipline.BOARD

        if disc == Discipline.ROPE:
            rope_count += 1
            record_threshold("also_rope", rope_count, adt)
        elif disc == Discipline.BOARD:
            board_count += 1
            record_threshold("also_board", board_count, adt)

        if not polyvalent_done:
            last_disc_date[disc] = sdate
            if len(last_disc_date) == 3 and (sdate - min(last_disc_date.values())).days <= 30:
                polyvalent_done = True
                record_threshold("polyvalent", 1, adt)

        if is_send:
            total_sends += 1
            record_threshold("hands_on_rock", total_sends, adt)

            wk = _iso_week(sdate)
            sends_by_week[wk] += 1
            if sends_by_week[wk] > max_sends_in_week:
                max_sends_in_week = sends_by_week[wk]
            record_threshold("intense_week", sends_by_week[wk], adt)

            sends_by_grade[grade_id] += 1
            if sends_by_grade[grade_id] > max_sends_same_grade:
                max_sends_same_grade = sends_by_grade[grade_id]
            record_threshold("pyramid", sends_by_grade[grade_id], adt)

            bt = a_board_type or g_board_type
            if bt is not None and bt not in board_families:
                board_families.add(bt)
                record_threshold("know_the_boards", len(board_families), adt)

        if is_flash:
            total_flashes += 1
            record_threshold("first_flash", total_flashes, adt)
            record_threshold("spark", total_flashes, adt)

        if comp_id is not None:
            wk = _iso_week(sdate)
            comp_wk = (comp_id, wk)
            if comp_wk not in seen_league_weeks:
                seen_league_weeks.add(comp_wk)
                record_threshold("league_regular", len(seen_league_weeks), adt)
            if comp_id not in seen_league_comps:
                seen_league_comps.add(comp_id)
                record_threshold("league_veteran", len(seen_league_comps), adt)

            if is_send:
                league_points += 1
                record_threshold("first_league_point", league_points, adt)
                league_week_sends[comp_wk] += 1
                if league_week_sends[comp_wk] > max_league_week_sends:
                    max_league_week_sends = league_week_sends[comp_wk]
                record_threshold("league_week", league_week_sends[comp_wk], adt)

    # --- 3. Exercises work time & Sense reps ---
    total_work_seconds = 0
    for _eid, sid, work_sec, e_created in exercise_rows:
        sec = work_sec or 0
        if sec > 0:
            total_work_seconds += sec
            _, _, sdate, _, sdt = session_meta[sid]
            edt = e_created if (e_created and e_created.date() == sdate) else sdt
            record_threshold("accumulated_work", total_work_seconds, edt)

    total_sense_reps = 0
    if need_sense and session_ids:
        sense_rows = (
            db.query(SenseRep.measured_at, SenseRep.created_at)
            .join(ClimbingSession, SenseRep.session_id == ClimbingSession.id)
            .filter(ClimbingSession.user_id == user.id, SenseRep.source == "sense")
            .order_by(SenseRep.measured_at.asc(), SenseRep.id.asc())
            .all()
        )
        for r_meas, r_crt in sense_rows:
            total_sense_reps += 1
            rdt = r_meas or r_crt or datetime.utcnow()
            record_threshold("first_sense_rep", total_sense_reps, rdt)
            record_threshold("fine_sensor", total_sense_reps, rdt)

    # --- 4. Profile, friendships & anniversary ---
    profile_ready = 0
    if need_profile:
        profile_ready = 1 if (bool(user.profile_picture) and user.home_gym_id is not None) else 0
        if profile_ready:
            record_threshold("profile_ready", 1, user.updated_at or datetime.utcnow())

    accepted_friends = 0
    if need_social:
        friend_rows = (
            db.query(Friendship.updated_at, Friendship.created_at)
            .filter(
                or_(Friendship.user_id == user.id, Friendship.friend_id == user.id),
                Friendship.status == FriendshipStatus.ACCEPTED,
            )
            .order_by(Friendship.updated_at.asc(), Friendship.created_at.asc(), Friendship.id.asc())
            .all()
        )
        for f_upd, f_crt in friend_rows:
            accepted_friends += 1
            record_threshold("rope_team", accepted_friends, f_upd or f_crt or datetime.utcnow())

    anniversary_years = 0
    if do_session_metrics and session_ids:
        first_date = session_meta[session_ids[0]][2]
        for yr in (1, 2, 3, 5):
            anniv_date = _add_years(first_date, yr)
            if today >= anniv_date:
                anniversary_years = yr
                record_threshold(
                    "chalkin_anniversary",
                    yr,
                    datetime.combine(anniv_date, time(0, 0)),
                )

    current_values.update({
        "first_session": total_sessions,
        "consistent": total_sessions,
        "hands_on_rock": total_sends,
        "double_digit": max_sends_in_session,
        "marathon_session": max_blocks_in_session,
        "intense_week": max_sends_in_week,
        "pyramid": max_sends_same_grade,
        "first_flash": total_flashes,
        "spark": total_flashes,
        "flash_streak": max_flashes_in_session,
        "warming_up": max_streak,
        "rhythm": max_streak,
        "full_year": len(completed_years),
        "comeback": max_gap_days,
        "full_week": max_days_in_week,
        "weekend_warrior": weekend_sessions,
        "explorer": len(seen_gyms),
        "weekly_tourist": max_gyms_in_week,
        "like_home": max_sessions_same_gym,
        "return_to_origin": 1 if returned_to_origin else 0,
        "also_rope": rope_count,
        "also_board": board_count,
        "know_the_boards": len(board_families),
        "polyvalent": 1 if polyvalent_done else 0,
        "train_at_home": home_sessions,
        "first_routine": routine_sessions,
        "routine_regular": routine_sessions,
        "accumulated_work": total_work_seconds,
        "first_sense_rep": total_sense_reps,
        "fine_sensor": total_sense_reps,
        "complete_session": complete_sessions,
        "first_league_point": league_points,
        "league_week": max_league_week_sends,
        "league_regular": len(seen_league_weeks),
        "league_veteran": len(seen_league_comps),
        "profile_ready": profile_ready,
        "rope_team": accepted_friends,
        "chalkin_anniversary": anniversary_years,
    })

    return current_values, earned


def sync_user_achievements(
    db: DBSession,
    user: User,
    today: Optional[date] = None,
    scope: str = "full",
    mark_seen: bool = False,
) -> Tuple[Dict[str, int], Dict[Tuple[str, int], datetime]]:
    """
    Evaluate achievements for ``user`` and persist any newly unlocked tiers
    to ``user_achievements`` without overwriting existing ``unlocked_at`` dates.
    """
    current_values, earned = _evaluate_metrics(db, user, today=today, scope=scope)

    existing_rows = (
        db.query(UserAchievement.achievement_key, UserAchievement.tier, UserAchievement.unlocked_at)
        .filter(UserAchievement.user_id == user.id)
        .all()
    )
    persisted: Dict[Tuple[str, int], datetime] = {
        (k, t): uat for k, t, uat in existing_rows
    }

    to_insert: List[UserAchievement] = []
    for (key, tier), unlocked_at in earned.items():
        if (key, tier) not in persisted:
            to_insert.append(
                UserAchievement(
                    user_id=user.id,
                    achievement_key=key,
                    tier=tier,
                    unlocked_at=unlocked_at,
                    seen_at=unlocked_at if mark_seen else None,
                )
            )

    if to_insert:
        for row in to_insert:
            try:
                with db.begin_nested():
                    db.add(row)
                    db.flush()
                persisted[(row.achievement_key, row.tier)] = row.unlocked_at
            except IntegrityError:
                existing = (
                    db.query(UserAchievement.unlocked_at)
                    .filter(
                        and_(
                            UserAchievement.user_id == user.id,
                            UserAchievement.achievement_key == row.achievement_key,
                            UserAchievement.tier == row.tier,
                        )
                    )
                    .first()
                )
                if existing:
                    persisted[(row.achievement_key, row.tier)] = existing[0]
        db.commit()

    return current_values, persisted


def safe_sync_user_achievements(
    db: DBSession, user_id: int, scope: str = "full"
) -> None:
    """Fast, scoped best-effort evaluation hook called after write mutations."""
    user = db.query(User).filter(User.id == user_id).first()
    if user is None:
        return
    sync_user_achievements(db, user, scope=scope)


def backfill_all_users(db: DBSession, mark_seen: bool = False) -> Dict[int, int]:
    """
    Retroactively evaluate and persist achievements for every user in the DB.
    Returns ``{user_id: total_unlocked_tiers}``.
    """
    summary: Dict[int, int] = {}
    users = db.query(User).order_by(User.id.asc()).all()
    for user in users:
        _, persisted = sync_user_achievements(
            db, user, scope="full", mark_seen=mark_seen
        )
        summary[user.id] = len(persisted)
    return summary


def get_unseen_achievements(
    db: DBSession, user: User, today: Optional[date] = None
) -> UnseenAchievementsResponse:
    """
    Return newly unlocked achievements not yet seen by ``user``.
    Also checks time-based anniversary unlocks (~0.2ms) so anniversaries
    appear automatically when opening the app.

    When multiple tiers of the same achievement are unseen simultaneously
    (e.g. initial retroactive backfill), only the highest unseen tier is
    surfaced per achievement so the user is not shown duplicates.
    """
    sync_user_achievements(db, user, today=today, scope="anniversary")

    rows: List[UserAchievement] = (
        db.query(UserAchievement)
        .filter(
            UserAchievement.user_id == user.id,
            UserAchievement.seen_at.is_(None),
        )
        .order_by(UserAchievement.unlocked_at.desc(), UserAchievement.tier.desc())
        .all()
    )

    # Deduplicate by achievement_key keeping the highest unseen tier
    best_by_key: Dict[str, UserAchievement] = {}
    for row in rows:
        prev = best_by_key.get(row.achievement_key)
        if prev is None or row.tier > prev.tier:
            best_by_key[row.achievement_key] = row

    unlocks: List[UnseenAchievementUnlock] = []
    for row in sorted(
        best_by_key.values(),
        key=lambda r: (r.unlocked_at, r.tier),
        reverse=True,
    ):
        defn = ACHIEVEMENT_BY_KEY.get(row.achievement_key)
        if defn is None or row.tier < 1 or row.tier > len(defn.tiers):
            continue
        cat = CATEGORY_BY_ID[defn.category]
        display_tier = "single" if defn.kind == "single" else f"t{row.tier}"
        pill = defn.tiers[row.tier - 1].pill
        unlocks.append(
            UnseenAchievementUnlock(
                id=row.id,
                key=defn.key,
                category=defn.category,
                category_name=cat.name,
                title=defn.title,
                description=defn.description,
                icon=defn.icon,
                kind=defn.kind,
                color=cat.color,
                tier=row.tier,
                max_tier=len(defn.tiers),
                display_tier=display_tier,
                pill=pill,
                unlocked_at=row.unlocked_at,
            )
        )

    return UnseenAchievementsResponse(unlocks=unlocks)


def mark_achievements_seen(
    db: DBSession, user_id: int, ids: Optional[List[int]] = None
) -> int:
    """
    Mark unseen achievements for ``user_id`` as seen.
    If ``ids`` is provided, also marks lower unseen tiers of the same
    achievements so deduplicated popups never re-appear.
    """
    now = datetime.utcnow()
    q = db.query(UserAchievement).filter(
        UserAchievement.user_id == user_id,
        UserAchievement.seen_at.is_(None),
    )
    if ids:
        target_keys = [
            r[0]
            for r in db.query(UserAchievement.achievement_key)
            .filter(UserAchievement.user_id == user_id, UserAchievement.id.in_(ids))
            .distinct()
            .all()
        ]
        if not target_keys:
            return 0
        q = q.filter(UserAchievement.achievement_key.in_(target_keys))

    updated = q.update({UserAchievement.seen_at: now}, synchronize_session=False)
    if updated:
        db.commit()
    return updated


def get_user_achievements(
    db: DBSession, user: User, today: Optional[date] = None
) -> UserAchievementsResponse:
    """Evaluate, persist any new unlocks, and assemble the API response."""
    current_values, persisted = sync_user_achievements(db, user, today=today)

    items: List[AchievementItem] = []
    cat_unlocked: Dict[str, int] = defaultdict(int)
    cat_total: Dict[str, int] = defaultdict(int)
    total_tiers_unlocked = 0
    total_tiers = 0

    for defn in ACHIEVEMENTS:
        cat = CATEGORY_BY_ID[defn.category]
        cat_total[defn.category] += 1
        max_tier = len(defn.tiers)
        total_tiers += max_tier

        tier_statuses: List[AchievementTierStatus] = []
        unlocked_tier = 0
        latest_unlocked_at: Optional[datetime] = None
        first_unlocked_at: Optional[datetime] = None

        for idx, t in enumerate(defn.tiers, start=1):
            uat = persisted.get((defn.key, idx))
            is_unlocked = uat is not None
            if is_unlocked:
                unlocked_tier = idx
                total_tiers_unlocked += 1
                if first_unlocked_at is None or uat < first_unlocked_at:
                    first_unlocked_at = uat
                if latest_unlocked_at is None or uat > latest_unlocked_at:
                    latest_unlocked_at = uat
            tier_statuses.append(
                AchievementTierStatus(
                    tier=idx,
                    threshold=t.threshold,
                    pill=t.pill,
                    unlocked=is_unlocked,
                    unlocked_at=uat,
                )
            )

        if unlocked_tier > 0:
            cat_unlocked[defn.category] += 1

        if unlocked_tier == 0:
            display_tier = "locked"
            pill = defn.tiers[0].pill
        elif defn.kind == "single":
            display_tier = "single"
            pill = defn.tiers[0].pill
        else:
            display_tier = f"t{unlocked_tier}"
            pill = defn.tiers[unlocked_tier - 1].pill

        current = current_values.get(defn.key, 0)
        if unlocked_tier >= max_tier:
            next_threshold = None
            progress_ratio = 1.0
        else:
            next_threshold = defn.tiers[unlocked_tier].threshold
            progress_ratio = min(1.0, max(0.0, current / next_threshold)) if next_threshold > 0 else 0.0

        items.append(
            AchievementItem(
                key=defn.key,
                category=defn.category,
                title=defn.title,
                description=defn.description,
                icon=defn.icon,
                kind=defn.kind,
                color=cat.color,
                unlocked_tier=unlocked_tier,
                max_tier=max_tier,
                display_tier=display_tier,
                pill=pill,
                unlocked_at=latest_unlocked_at,
                first_unlocked_at=first_unlocked_at,
                current_value=current,
                next_threshold=next_threshold,
                progress_ratio=round(progress_ratio, 4),
                progress_text=_format_progress(defn, current, next_threshold, unlocked_tier),
                tiers=tier_statuses,
            )
        )

    categories_info = [
        AchievementCategoryInfo(
            id=c.id,
            name=c.name,
            color=c.color,
            unlocked_count=cat_unlocked[c.id],
            total_count=cat_total[c.id],
        )
        for c in CATEGORIES
    ]

    unlocked_items = [it for it in items if it.unlocked_tier > 0]
    recent_unlocks = sorted(
        unlocked_items,
        key=lambda it: (
            it.unlocked_at or datetime.min,
            it.unlocked_tier,
        ),
        reverse=True,
    )[:6]

    return UserAchievementsResponse(
        user_id=user.id,
        username=user.username,
        unlocked_count=len(unlocked_items),
        total_count=len(items),
        unlocked_tiers_count=total_tiers_unlocked,
        total_tiers_count=total_tiers,
        categories=categories_info,
        achievements=items,
        recent_unlocks=recent_unlocks,
    )
