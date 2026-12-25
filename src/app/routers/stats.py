"""
Stats router - user statistics and analytics (the Strava-like magic).
"""
from typing import List, Optional
from datetime import date, timedelta
from fastapi import APIRouter, Depends, Query
from sqlalchemy.orm import Session
from sqlalchemy import func, desc

from app.db.base import get_db
from app.core.deps import get_current_user
from app.models.user import User
from app.models.session import Session as ClimbingSession
from app.models.ascent import Ascent, AscentStatus
from app.models.board import BoardType, Discipline
from app.models.grade import Grade
from app.models.gym import Gym
from app.schemas.stats import (
    BoardGradeDistribution,
    BoardStats,
    BoardTypeStats,
    DisciplineStats,
    UserStats,
    GradeDistribution,
    WeeklyStats,
    GymStats,
)
from app.services import wrapped as wrapped_service

router = APIRouter(prefix="/stats", tags=["Statistics"])


@router.get("/me", response_model=UserStats)
def get_my_stats(
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Get comprehensive statistics for the current user.
    This is the main stats endpoint - like Strava's dashboard.
    """
    today = date.today()
    week_ago = today - timedelta(days=7)
    month_ago = today - timedelta(days=30)
    
    # Get all user's sessions
    sessions = db.query(ClimbingSession).filter(
        ClimbingSession.user_id == current_user.id
    ).all()
    
    session_ids = [s.id for s in sessions]
    
    # Get all ascents
    ascents = db.query(Ascent).filter(
        Ascent.session_id.in_(session_ids)
    ).all() if session_ids else []

    sessions_by_id = {s.id: s for s in sessions}
    grade_ids = {a.grade_id for a in ascents}
    grades_by_id = {
        g.id: g
        for g in db.query(Grade).filter(Grade.id.in_(grade_ids)).all()
    } if grade_ids else {}
    gym_ids = {s.gym_id for s in sessions if s.gym_id}
    gyms_by_id = {
        g.id: g
        for g in db.query(Gym).filter(Gym.id.in_(gym_ids)).all()
    } if gym_ids else {}

    def discipline_of(ascent) -> Discipline:
        grade = grades_by_id.get(ascent.grade_id)
        return (grade.discipline if grade and grade.discipline else Discipline.BOULDER)

    boulder_ascents = [a for a in ascents if discipline_of(a) == Discipline.BOULDER]
    rope_ascents = [a for a in ascents if discipline_of(a) == Discipline.ROPE]
    board_ascents = [a for a in ascents if discipline_of(a) == Discipline.BOARD]

    send_statuses = [
        AscentStatus.SEND, AscentStatus.REPEAT, AscentStatus.FLASH
    ]

    def stats_for(items) -> dict:
        """Totals and hardest sent grade for a set of ascents."""
        completed = [a for a in items if a.status in send_statuses]
        max_grade = None
        max_difficulty = None
        for ascent in completed:
            grade = grades_by_id.get(ascent.grade_id)
            if grade and (
                max_difficulty is None
                or grade.relative_difficulty > max_difficulty
            ):
                max_difficulty = grade.relative_difficulty
                max_grade = grade.label
        return {
            "total_ascents": len(
                [a for a in items if a.status != AscentStatus.PROJECT]
            ),
            "unique_ascents": len(
                [a for a in completed if a.status in [
                    AscentStatus.SEND, AscentStatus.FLASH
                ]]
            ),
            "sends": len(completed),
            "flashes": len(
                [a for a in items if a.status == AscentStatus.FLASH]
            ),
            "max_grade": max_grade,
            "max_relative_difficulty": max_difficulty,
        }

    def distribution_for(items, with_board: bool = False):
        """Group ascents by (grade, gym), as the existing boulder chart does."""
        grouped = {}
        for ascent in items:
            session = sessions_by_id.get(ascent.session_id)
            if not session:
                continue
            key = (ascent.grade_id, session.gym_id)
            bucket = grouped.setdefault(
                key, {"count": 0, "sends": 0, "flashes": 0}
            )
            bucket["count"] += 1
            if ascent.status in send_statuses:
                bucket["sends"] += 1
            if ascent.status == AscentStatus.FLASH:
                bucket["flashes"] += 1

        result = []
        for (grade_id, gym_id), counts in grouped.items():
            grade = grades_by_id.get(grade_id)
            gym = gyms_by_id.get(gym_id) if gym_id else None
            if not grade or not gym:
                continue
            data = {
                "grade_label": grade.label,
                "gym_name": gym.name,
                "color_hex": grade.color_hex,
                "relative_difficulty": grade.relative_difficulty,
                "count": counts["count"],
                "sends": counts["sends"],
                "flashes": counts["flashes"],
            }
            if with_board:
                result.append(
                    BoardGradeDistribution(
                        board_type=grade.board_type, **data
                    )
                )
            else:
                result.append(GradeDistribution(**data))

        result.sort(
            key=lambda x: (x.gym_name or "", x.relative_difficulty)
        )
        return result

    def boards_by_type(items):
        result = []
        for board_type in BoardType:
            subset = [
                a for a in items
                if (
                    grades_by_id.get(a.grade_id) is not None
                    and grades_by_id[a.grade_id].board_type == board_type
                )
            ]
            if not subset:
                continue
            result.append(
                BoardTypeStats(board_type=board_type, **stats_for(subset))
            )
        return result

    boulder_stats = stats_for(boulder_ascents)

    # Basic counts (boulder only: the top-level fields are the historical
    # boulder dashboard, while rope and boards have their own sections).
    total_sessions = len(sessions)
    total_ascents = boulder_stats["total_ascents"]
    unique_ascents = boulder_stats["unique_ascents"]
    total_sends = boulder_stats["sends"]
    total_flashes = boulder_stats["flashes"]
    
    # Time-based filtering
    sessions_this_week = len([s for s in sessions if s.date >= week_ago])
    sessions_this_month = len([s for s in sessions if s.date >= month_ago])
    
    week_session_ids = [s.id for s in sessions if s.date >= week_ago]
    month_session_ids = [s.id for s in sessions if s.date >= month_ago]
    
    ascents_this_week = [a for a in boulder_ascents if a.session_id in week_session_ids]
    ascents_this_month = len([a for a in boulder_ascents if a.session_id in month_session_ids])
    
    # Sends and flashes this week
    sends_this_week = len([a for a in ascents_this_week if a.status in [AscentStatus.SEND, AscentStatus.REPEAT, AscentStatus.FLASH]])
    flashes_this_week = len([a for a in ascents_this_week if a.status == AscentStatus.FLASH])
    ascents_this_week_count = len(ascents_this_week)
    
    # Max grade calculations
    max_grade_ever = None
    max_grade_ever_gym = None
    max_relative_difficulty = None
    current_max_grade = None
    current_max_grade_gym = None
    
    if boulder_ascents:
        # Get max difficulty ever (only sends)
        send_ascents = [a for a in boulder_ascents if a.status in send_statuses]
        if send_ascents:
            # Find the ascent with max grade
            max_ascent = None
            max_difficulty = 0
            for ascent in send_ascents:
                grade = grades_by_id.get(ascent.grade_id)
                if grade and grade.relative_difficulty > max_difficulty:
                    max_difficulty = grade.relative_difficulty
                    max_ascent = ascent
                    max_grade_ever = grade.label
                    max_relative_difficulty = grade.relative_difficulty
            
            # Get gym name for max grade
            if max_ascent:
                session = sessions_by_id.get(max_ascent.session_id)
                if session and session.gym_id:
                    gym = gyms_by_id.get(session.gym_id)
                    if gym:
                        max_grade_ever_gym = gym.name
        
        # Current max (last 30 days)
        recent_send_ascents = [a for a in send_ascents if a.session_id in month_session_ids]
        if recent_send_ascents:
            # Find the ascent with max grade in last 30 days
            current_max_ascent = None
            current_max_difficulty = 0
            for ascent in recent_send_ascents:
                grade = grades_by_id.get(ascent.grade_id)
                if grade and grade.relative_difficulty > current_max_difficulty:
                    current_max_difficulty = grade.relative_difficulty
                    current_max_ascent = ascent
                    current_max_grade = grade.label
            
            # Get gym name for current max
            if current_max_ascent:
                session = sessions_by_id.get(current_max_ascent.session_id)
                if session and session.gym_id:
                    gym = gyms_by_id.get(session.gym_id)
                    if gym:
                        current_max_grade_gym = gym.name
    
    # Grade distribution (boulder keeps the historical chart)
    grade_distribution = (
        distribution_for(boulder_ascents) if boulder_ascents else []
    )
    rope_grade_distribution = (
        distribution_for(rope_ascents) if rope_ascents else []
    )
    board_grade_distribution = (
        distribution_for(board_ascents, with_board=True)
        if board_ascents else []
    )
    
    # Gym breakdown (pre-grouped O(S+A) + single batched Gym query)
    gym_breakdown = []
    gym_session_counts: dict[int, int] = {}
    gym_ascent_counts: dict[int, int] = {}
    ascent_counts_by_session: dict[int, int] = {}
    for ascent in ascents:
        ascent_counts_by_session[ascent.session_id] = (
            ascent_counts_by_session.get(ascent.session_id, 0) + 1
        )

    for session in sessions:
        gid = session.gym_id
        if gid is None:
            continue
        gym_session_counts[gid] = gym_session_counts.get(gid, 0) + 1
        gym_ascent_counts[gid] = gym_ascent_counts.get(gid, 0) + ascent_counts_by_session.get(session.id, 0)

    gyms_by_id = (
        {g.id: g for g in db.query(Gym).filter(Gym.id.in_(list(gym_session_counts.keys()))).all()}
        if gym_session_counts
        else {}
    )
    for gym_id, session_count in gym_session_counts.items():
        gym = gyms_by_id.get(gym_id)
        if gym:
            gym_breakdown.append(GymStats(
                gym_id=gym_id,
                gym_name=gym.name,
                total_sessions=session_count,
                total_ascents=gym_ascent_counts.get(gym_id, 0)
            ))
    
    # Sort by sessions
    gym_breakdown.sort(key=lambda x: x.total_sessions, reverse=True)
    
    # Weekly progress (last 8 weeks)
    weekly_progress = []
    for i in range(8):
        week_end = today - timedelta(days=i * 7)
        week_start = week_end - timedelta(days=6)
        
        week_sessions = [s for s in sessions if week_start <= s.date <= week_end]
        week_session_ids = [s.id for s in week_sessions]
        week_ascents = [a for a in boulder_ascents if a.session_id in week_session_ids]
        week_unique_ascents = [a for a in week_ascents if a.status in [AscentStatus.SEND, AscentStatus.FLASH]]  # For graphs
        
        week_sends = [a for a in week_ascents if a.status in [AscentStatus.SEND, AscentStatus.REPEAT, AscentStatus.FLASH]]
        week_flashes = [a for a in week_ascents if a.status == AscentStatus.FLASH]
        
        max_sent = None
        max_diff = None
        if week_sends:
            for ascent in week_sends:
                grade = grades_by_id.get(ascent.grade_id)
                if grade and (max_diff is None or grade.relative_difficulty > max_diff):
                    max_sent = grade.label
                    max_diff = grade.relative_difficulty
        
        weekly_progress.append(WeeklyStats(
            week_start=week_start,
            week_end=week_end,
            total_sessions=len(week_sessions),
            total_ascents=len(week_ascents),
            unique_ascents=len(week_unique_ascents),
            total_sends=len(week_sends),
            total_flashes=len(week_flashes),
            max_grade_sent=max_sent,
            max_relative_difficulty=max_diff
        ))
    
    # Reverse to show oldest first
    weekly_progress.reverse()
    
    return UserStats(
        total_sessions=total_sessions,
        total_ascents=total_ascents,
        unique_ascents=unique_ascents,
        total_sends=total_sends,
        total_flashes=total_flashes,
        max_grade_ever=max_grade_ever,
        max_grade_ever_gym=max_grade_ever_gym,
        max_relative_difficulty=max_relative_difficulty,
        current_max_grade=current_max_grade,
        current_max_grade_gym=current_max_grade_gym,
        max_grade_label=max_grade_ever,  # Alias for frontend
        message=_generate_motivational_message(sessions_this_week, sends_this_week, flashes_this_week),
        sessions_this_week=sessions_this_week,
        sessions_this_month=sessions_this_month,
        ascents_this_week=ascents_this_week_count,
        ascents_this_month=ascents_this_month,
        sends_this_week=sends_this_week,
        flashes_this_week=flashes_this_week,
        grade_distribution=grade_distribution,
        weekly_progress=weekly_progress,
        gym_breakdown=gym_breakdown,
        rope_stats=DisciplineStats(**stats_for(rope_ascents)),
        board_stats=BoardStats(
            **stats_for(board_ascents),
            by_type=boards_by_type(board_ascents),
        ),
        rope_grade_distribution=rope_grade_distribution,
        board_grade_distribution=board_grade_distribution,
    )


@router.get("/summary")
def get_quick_summary(
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Get a quick summary for the dashboard.
    Lighter than the full stats endpoint.
    """
    today = date.today()
    week_ago = today - timedelta(days=7)
    
    # This week's sessions
    sessions = db.query(ClimbingSession).filter(
        ClimbingSession.user_id == current_user.id,
        ClimbingSession.date >= week_ago
    ).all()
    
    session_ids = [s.id for s in sessions]
    
    # Ascents this week
    ascents = db.query(Ascent).filter(
        Ascent.session_id.in_(session_ids)
    ).all() if session_ids else []

    grade_ids = {a.grade_id for a in ascents}
    grades = {
        g.id: g
        for g in db.query(Grade).filter(Grade.id.in_(grade_ids)).all()
    } if grade_ids else {}

    def discipline_for(ascent) -> Discipline:
        grade = grades.get(ascent.grade_id)
        return grade.discipline if grade and grade.discipline else Discipline.BOULDER

    boulder_ascents = [a for a in ascents if discipline_for(a) == Discipline.BOULDER]
    rope_ascents = [a for a in ascents if discipline_for(a) == Discipline.ROPE]
    board_ascents = [a for a in ascents if discipline_for(a) == Discipline.BOARD]

    sends = [a for a in boulder_ascents if a.status in [AscentStatus.SEND, AscentStatus.REPEAT, AscentStatus.FLASH]]
    flashes = [a for a in boulder_ascents if a.status == AscentStatus.FLASH]

    def hardest(items):
        best_label = None
        best_difficulty = None
        for ascent in items:
            if ascent.status not in [
                AscentStatus.SEND, AscentStatus.REPEAT, AscentStatus.FLASH
            ]:
                continue
            grade = grades.get(ascent.grade_id)
            if grade and (
                best_difficulty is None
                or grade.relative_difficulty > best_difficulty
            ):
                best_difficulty = grade.relative_difficulty
                best_label = grade.label
        return best_label

    # Max grade this week (boulder keeps the historical field)
    max_grade = hardest(boulder_ascents)
    
    return {
        "sessions_this_week": len(sessions),
        "ascents_this_week": len(ascents),
        "sends_this_week": len(sends),
        "flashes_this_week": len(flashes),
        "max_grade_this_week": max_grade,
        "boulder_ascents_this_week": len(boulder_ascents),
        "rope_ascents_this_week": len(rope_ascents),
        "board_ascents_this_week": len(board_ascents),
        "max_rope_grade_this_week": hardest(rope_ascents),
        "max_board_grade_this_week": hardest(board_ascents),
        "message": _generate_motivational_message(len(sessions), len(sends), len(flashes))
    }


def _generate_motivational_message(sessions: int, sends: int, flashes: int) -> str:
    """Generate a fun motivational message based on activity."""
    if sessions == 0:
        return "¡Es hora de volver al rocódromo! 🧗"
    elif sends == 0:
        return f"🧗 ¡{sessions} sesión{'es' if sessions > 1 else ''} esta semana! Añade tus bloques para trackear tu progreso."
    elif flashes >= 3:
        return f"🔥 ¡{flashes} flashes esta semana! ¡Estás que ardes!"
    elif sends >= 10:
        return f"💪 ¡{sends} bloques completados! ¡Vas a tope para la Superliga!"
    elif flashes >= 1:
        return f"⚡ ¡{sends} bloques y {flashes} flash{'es' if flashes > 1 else ''}! ¡Sigue así!"
    elif sessions >= 3:
        return "🎯 ¡Gran consistencia! El volumen es la clave."
    else:
        return f"👍 ¡Buen trabajo! {sends} bloque{'s' if sends != 1 else ''} encadenado{'s' if sends != 1 else ''} esta semana."


@router.get("/yearly")
def get_yearly_stats(
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Get statistics for the last year.
    """
    today = date.today()
    year_ago = today - timedelta(days=365)
    
    # Get sessions from last year
    sessions = db.query(ClimbingSession).filter(
        ClimbingSession.user_id == current_user.id,
        ClimbingSession.date >= year_ago
    ).all()
    
    session_ids = [s.id for s in sessions]
    
    # Get all ascents from those sessions
    ascents = db.query(Ascent).filter(
        Ascent.session_id.in_(session_ids)
    ).all() if session_ids else []
    
    sends = [a for a in ascents if a.status in [AscentStatus.SEND, AscentStatus.REPEAT, AscentStatus.FLASH]]
    flashes = [a for a in ascents if a.status == AscentStatus.FLASH]
    
    # Max grade this year
    max_grade = None
    max_difficulty = None
    if sends:
        grade_ids = [a.grade_id for a in sends]
        max_g = db.query(Grade).filter(Grade.id.in_(grade_ids)).order_by(desc(Grade.relative_difficulty)).first()
        if max_g:
            max_grade = max_g.label
            max_difficulty = max_g.relative_difficulty
    
    # Monthly breakdown (12 real calendar months covering the full year without gaps)
    monthly_stats = []
    ascents_by_session: dict[int, list[Ascent]] = {}
    for a in ascents:
        ascents_by_session.setdefault(a.session_id, []).append(a)

    for i in range(12):
        # Step back i calendar months from today's month
        total_months = today.year * 12 + (today.month - 1) - i
        m_year, m_zero = divmod(total_months, 12)
        m_month = m_zero + 1
        month_start = date(m_year, m_month, 1)
        if m_month == 12:
            month_end = date(m_year, 12, 31)
        else:
            month_end = date(m_year, m_month + 1, 1) - timedelta(days=1)

        month_sessions = [s for s in sessions if month_start <= s.date <= month_end]
        month_ascents = [a for s in month_sessions for a in ascents_by_session.get(s.id, [])]
        month_unique_ascents = [a for a in month_ascents if a.status in [AscentStatus.SEND, AscentStatus.FLASH]]
        month_sends = [a for a in month_ascents if a.status in [AscentStatus.SEND, AscentStatus.REPEAT, AscentStatus.FLASH]]
        month_flashes = [a for a in month_ascents if a.status == AscentStatus.FLASH]
        
        monthly_stats.append({
            "month": month_start.strftime("%b"),
            "sessions": len(month_sessions),
            "ascents": len(month_ascents),
            "unique_ascents": len(month_unique_ascents),
            "sends": len(month_sends),
            "flashes": len(month_flashes)
        })
    
    monthly_stats.reverse()
    
    return {
        "total_sessions": len(sessions),
        "total_ascents": len(ascents),
        "total_sends": len(sends),
        "total_flashes": len(flashes),
        "max_grade": max_grade,
        "max_difficulty": max_difficulty,
        "monthly_stats": monthly_stats
    }


@router.get("/wrapped/summary")
def get_wrapped_summary(
    year: Optional[int] = Query(
        None,
        ge=2000,
        le=2100,
        description="Year (default: latest year with activity)",
    ),
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    """
    Light summary for the dashboard banner: key numbers of the annual wrap.
    """
    return wrapped_service.summary(db, current_user, year)


@router.get("/wrapped")
def get_wrapped(
    year: Optional[int] = Query(
        None,
        ge=2000,
        le=2100,
        description="Year (default: latest year with activity)",
    ),
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    """
    Everything the annual wrap needs in one request.

    Includes totals, gyms, grades, monthly activity, consistency, accepted
    friends and the leagues the user took part in. Slides are built client-side
    from this payload.
    """
    return wrapped_service.build(db, current_user, year)


@router.get("/friends-comparison")
def get_friends_comparison(
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Compare stats with friends.
    """
    from app.models.friendship import Friendship, FriendshipStatus
    from sqlalchemy import or_, and_
    
    today = date.today()
    month_ago = today - timedelta(days=30)
    
    # Get friends
    friendships = db.query(Friendship).filter(
        or_(
            and_(Friendship.user_id == current_user.id, Friendship.status == FriendshipStatus.ACCEPTED),
            and_(Friendship.friend_id == current_user.id, Friendship.status == FriendshipStatus.ACCEPTED)
        )
    ).all()
    
    friend_ids = []
    for f in friendships:
        if f.user_id == current_user.id:
            friend_ids.append(f.friend_id)
        else:
            friend_ids.append(f.user_id)
    
    # Include current user
    all_user_ids = [current_user.id] + friend_ids

    # Batch-load users, session counts, and boulder ascents (constant 4 queries)
    users_by_id = {
        u.id: u for u in db.query(User).filter(User.id.in_(all_user_ids)).all()
    }
    session_counts = dict(
        db.query(ClimbingSession.user_id, func.count(ClimbingSession.id))
        .filter(
            ClimbingSession.user_id.in_(all_user_ids),
            ClimbingSession.date >= month_ago,
        )
        .group_by(ClimbingSession.user_id)
        .all()
    )
    ascent_rows = (
        db.query(
            ClimbingSession.user_id,
            Ascent.status,
            Grade.label,
            Grade.relative_difficulty,
        )
        .join(Ascent, Ascent.session_id == ClimbingSession.id)
        .join(Grade, Ascent.grade_id == Grade.id)
        .filter(
            ClimbingSession.user_id.in_(all_user_ids),
            ClimbingSession.date >= month_ago,
            or_(Grade.discipline == Discipline.BOULDER, Grade.discipline.is_(None)),
        )
        .all()
    )

    per_user: dict[int, dict] = {
        uid: {
            "ascents": 0,
            "sends": 0,
            "flashes": 0,
            "max_grade": None,
            "max_difficulty": 0,
        }
        for uid in users_by_id
    }
    send_statuses = {AscentStatus.SEND, AscentStatus.REPEAT, AscentStatus.FLASH}
    for uid, a_status, g_label, g_diff in ascent_rows:
        bucket = per_user.get(uid)
        if bucket is None:
            continue
        bucket["ascents"] += 1
        if a_status == AscentStatus.FLASH:
            bucket["flashes"] += 1
        if a_status in send_statuses:
            bucket["sends"] += 1
            diff = g_diff if g_diff is not None else 0
            if bucket["max_grade"] is None or diff > bucket["max_difficulty"]:
                bucket["max_grade"] = g_label
                bucket["max_difficulty"] = diff

    comparison = []
    for user_id in all_user_ids:
        user = users_by_id.get(user_id)
        if not user:
            continue
        stats_entry = per_user[user_id]
        comparison.append({
            "user_id": user_id,
            "username": user.username,
            "is_current_user": user_id == current_user.id,
            "sessions": session_counts.get(user_id, 0),
            "ascents": stats_entry["ascents"],
            "sends": stats_entry["sends"],
            "flashes": stats_entry["flashes"],
            "max_grade": stats_entry["max_grade"],
            "max_difficulty": stats_entry["max_difficulty"],
        })
    
    # Sort by sends (descending)
    comparison.sort(key=lambda x: (x["sends"], x["flashes"]), reverse=True)
    
    # Add rank
    for i, entry in enumerate(comparison):
        entry["rank"] = i + 1
    
    return {
        "period": "Último mes",
        "comparison": comparison
    }


@router.get("/friends-leaderboard")
def get_friends_leaderboard(
    period: str = Query("total", description="Period filter: 'total' or 'year'"),
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Get leaderboard with friends by gym with grade distribution.
    """
    from app.models.friendship import Friendship, FriendshipStatus
    from sqlalchemy import or_, and_
    
    # Get friends
    friendships = db.query(Friendship).filter(
        or_(
            and_(Friendship.user_id == current_user.id, Friendship.status == FriendshipStatus.ACCEPTED),
            and_(Friendship.friend_id == current_user.id, Friendship.status == FriendshipStatus.ACCEPTED)
        )
    ).all()
    
    friend_ids = []
    for f in friendships:
        if f.user_id == current_user.id:
            friend_ids.append(f.friend_id)
        else:
            friend_ids.append(f.user_id)
    
    # Include current user
    all_user_ids = [current_user.id] + friend_ids
    
    # Calculate date filter for period
    date_filter = None
    if period == "year":
        date_filter = date.today() - timedelta(days=365)
    
    # Batch-load user info (1 query)
    users_info = {
        u.id: {
            "username": u.username,
            "is_current_user": u.id == current_user.id,
        }
        for u in db.query(User).filter(User.id.in_(all_user_ids)).all()
    }
    
    # Get all non-null gyms visited by users (1 query)
    visited_gym_ids = [
        gid
        for (gid,) in db.query(ClimbingSession.gym_id)
        .filter(
            ClimbingSession.user_id.in_(all_user_ids),
            ClimbingSession.gym_id.isnot(None),
        )
        .distinct()
        .all()
    ]
    if not visited_gym_ids:
        return {"gyms": []}

    # Batch-load gyms, boulder grades, and aggregated send counts (3 queries)
    gyms_by_id = {
        g.id: g for g in db.query(Gym).filter(Gym.id.in_(visited_gym_ids)).all()
    }
    grades_by_gym: dict[int, list[Grade]] = {}
    for grade in (
        db.query(Grade)
        .filter(
            Grade.gym_id.in_(visited_gym_ids),
            Grade.discipline == Discipline.BOULDER,
        )
        .order_by(Grade.gym_id, Grade.relative_difficulty)
        .all()
    ):
        grades_by_gym.setdefault(grade.gym_id, []).append(grade)

    sends_query = (
        db.query(
            ClimbingSession.gym_id,
            Ascent.grade_id,
            ClimbingSession.user_id,
            func.count(Ascent.id),
        )
        .join(Ascent, Ascent.session_id == ClimbingSession.id)
        .filter(
            ClimbingSession.user_id.in_(all_user_ids),
            ClimbingSession.gym_id.in_(visited_gym_ids),
            Ascent.status.in_([AscentStatus.SEND, AscentStatus.REPEAT, AscentStatus.FLASH]),
        )
    )
    if date_filter:
        sends_query = sends_query.filter(ClimbingSession.date >= date_filter)
    sends_counts = {
        (gid, grid, uid): cnt
        for gid, grid, uid, cnt in sends_query.group_by(
            ClimbingSession.gym_id, Ascent.grade_id, ClimbingSession.user_id
        ).all()
    }

    active_user_ids = [uid for uid in all_user_ids if uid in users_info]
    result = []

    for gym_id in visited_gym_ids:
        gym = gyms_by_id.get(gym_id)
        if not gym:
            continue
        grades = grades_by_gym.get(gym_id)
        if not grades:
            continue

        totals_by_user = {uid: 0 for uid in active_user_ids}
        grade_data = []
        for grade in grades:
            users_list = []
            for user_id in active_user_ids:
                cnt = sends_counts.get((gym_id, grade.id, user_id), 0)
                totals_by_user[user_id] += cnt
                users_list.append({
                    "user_id": user_id,
                    "username": users_info[user_id]["username"],
                    "is_current_user": users_info[user_id]["is_current_user"],
                    "sends": cnt,
                })
            grade_data.append({
                "grade_id": grade.id,
                "label": grade.label,
                "color": grade.color_hex or "#666",
                "difficulty": grade.relative_difficulty,
                "users": users_list,
            })

        user_totals = [
            {
                "user_id": user_id,
                "username": users_info[user_id]["username"],
                "is_current_user": users_info[user_id]["is_current_user"],
                "total_sends": totals_by_user[user_id],
            }
            for user_id in active_user_ids
        ]
        user_totals.sort(key=lambda x: x["total_sends"], reverse=True)
        for i, ut in enumerate(user_totals):
            ut["rank"] = i + 1

        result.append({
            "gym_id": gym_id,
            "gym_name": gym.name,
            "grades": grade_data,
            "user_totals": user_totals,
        })

    return {"gyms": result}


@router.get("/available-gyms")
def get_available_gyms_for_leaderboard(
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Get gyms that the user and friends have visited.
    """
    from app.models.friendship import Friendship, FriendshipStatus
    from sqlalchemy import or_, and_
    
    # Get friends
    friendships = db.query(Friendship).filter(
        or_(
            and_(Friendship.user_id == current_user.id, Friendship.status == FriendshipStatus.ACCEPTED),
            and_(Friendship.friend_id == current_user.id, Friendship.status == FriendshipStatus.ACCEPTED)
        )
    ).all()
    
    friend_ids = [current_user.id]
    for f in friendships:
        if f.user_id == current_user.id:
            friend_ids.append(f.friend_id)
        else:
            friend_ids.append(f.user_id)
    
    # Get unique gyms from all sessions (batched)
    gym_ids = [
        gid
        for (gid,) in db.query(ClimbingSession.gym_id)
        .filter(
            ClimbingSession.user_id.in_(friend_ids),
            ClimbingSession.gym_id.isnot(None),
        )
        .distinct()
        .all()
    ]
    if not gym_ids:
        return []
    return [
        {"id": gym.id, "name": gym.name}
        for gym in db.query(Gym).filter(Gym.id.in_(gym_ids)).all()
    ]


@router.get("/activity-calendar")
def get_activity_calendar(
    year: Optional[int] = Query(None, ge=2000, le=2100, description="Year to display (default: current year)"),
    month: Optional[int] = Query(None, ge=1, le=12, description="Month to display (1-12, default: current month)"),
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Get activity calendar data (similar to GitHub/Strava contribution graph).
    Returns:
    - activity_days: dict with date as key and session count as value (for specified month)
    - consecutive_weeks: number of consecutive weeks with at least one session (unlimited)
    - year, month: the displayed month
    """
    today = date.today()
    
    # Default to current year/month if not specified
    display_year = year if year else today.year
    display_month = month if month else today.month
    
    # Validate that we don't go back more than 12 months
    requested_date = date(display_year, display_month, 1)
    one_year_ago = today.replace(day=1) - timedelta(days=365)
    if requested_date < one_year_ago:
        requested_date = one_year_ago
        display_year = requested_date.year
        display_month = requested_date.month
    
    # Don't allow future months
    if requested_date > today.replace(day=1):
        display_year = today.year
        display_month = today.month
    
    # Get ALL sessions (no date limit) for calculating consecutive weeks
    all_sessions = db.query(ClimbingSession).filter(
        ClimbingSession.user_id == current_user.id
    ).order_by(ClimbingSession.date).all()
    
    # Build activity map with ALL sessions for consecutive weeks calculation
    all_activity_days = {}
    for session in all_sessions:
        date_str = session.date.isoformat()
        all_activity_days[date_str] = all_activity_days.get(date_str, 0) + 1
    
    # Calculate consecutive weeks (unlimited time range)
    consecutive_weeks = 0
    current_week_start = today - timedelta(days=today.weekday())  # Start of current week (Monday)
    
    # Check if current week has activity
    current_week_has_activity = False
    for i in range(7):
        check_date = current_week_start + timedelta(days=i)
        if check_date > today:
            break
        date_str = check_date.isoformat()
        if date_str in all_activity_days:
            current_week_has_activity = True
            break
    
    # If current week has no activity, start counting from previous week
    # This gives margin to complete activity in the current week
    if not current_week_has_activity:
        current_week_start -= timedelta(days=7)
    
    while True:
        week_end = current_week_start + timedelta(days=6)
        week_has_activity = False
        
        # Check if this week has any activity
        for i in range(7):
            check_date = current_week_start + timedelta(days=i)
            if check_date > today:
                break
            date_str = check_date.isoformat()
            if date_str in all_activity_days:
                week_has_activity = True
                break
        
        if week_has_activity:
            consecutive_weeks += 1
            current_week_start -= timedelta(days=7)  # Go to previous week
        else:
            break  # Streak broken
    
    # Build activity map for display (extended to include complete weeks)
    first_day_of_month = date(display_year, display_month, 1)
    if display_month == 12:
        last_day_of_month = date(display_year + 1, 1, 1) - timedelta(days=1)
    else:
        last_day_of_month = date(display_year, display_month + 1, 1) - timedelta(days=1)
    
    # Calculate first Monday before or on the first day of the month
    first_day_of_week = first_day_of_month.weekday()  # 0=Monday, 6=Sunday
    calendar_start = first_day_of_month - timedelta(days=first_day_of_week)
    
    # Calculate last Sunday after or on the last day of the month
    last_day_of_week = last_day_of_month.weekday()
    days_to_add = 6 - last_day_of_week  # Days until Sunday
    calendar_end = last_day_of_month + timedelta(days=days_to_add)
    
    # Build activity map for the entire calendar display range
    activity_days = {}
    for session in all_sessions:
        if calendar_start <= session.date <= calendar_end:
            date_str = session.date.isoformat()
            activity_days[date_str] = activity_days.get(date_str, 0) + 1
    
    return {
        "activity_days": activity_days,
        "consecutive_weeks": consecutive_weeks,
        "year": display_year,
        "month": display_month
    }