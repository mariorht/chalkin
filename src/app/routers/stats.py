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
from app.models.grade import Grade
from app.models.gym import Gym
from app.schemas.stats import UserStats, GradeDistribution, WeeklyStats, GymStats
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
    
    # Basic counts
    total_sessions = len(sessions)
    total_ascents = len([a for a in ascents if a.status != AscentStatus.PROJECT])  # All boulders including repeats, but not projects
    unique_ascents = len([a for a in ascents if a.status in [AscentStatus.SEND, AscentStatus.FLASH]])  # Only unique completions
    total_sends = len([a for a in ascents if a.status in [AscentStatus.SEND, AscentStatus.REPEAT, AscentStatus.FLASH]])
    total_flashes = len([a for a in ascents if a.status == AscentStatus.FLASH])
    
    # Time-based filtering
    sessions_this_week = len([s for s in sessions if s.date >= week_ago])
    sessions_this_month = len([s for s in sessions if s.date >= month_ago])
    
    week_session_ids = [s.id for s in sessions if s.date >= week_ago]
    month_session_ids = [s.id for s in sessions if s.date >= month_ago]
    
    ascents_this_week = [a for a in ascents if a.session_id in week_session_ids]
    ascents_this_month = len([a for a in ascents if a.session_id in month_session_ids])
    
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
    
    if ascents:
        # Get max difficulty ever (only sends)
        send_ascents = [a for a in ascents if a.status in [AscentStatus.SEND, AscentStatus.REPEAT, AscentStatus.FLASH]]
        if send_ascents:
            # Find the ascent with max grade
            max_ascent = None
            max_difficulty = 0
            for ascent in send_ascents:
                grade = db.query(Grade).filter(Grade.id == ascent.grade_id).first()
                if grade and grade.relative_difficulty > max_difficulty:
                    max_difficulty = grade.relative_difficulty
                    max_ascent = ascent
                    max_grade_ever = grade.label
                    max_relative_difficulty = grade.relative_difficulty
            
            # Get gym name for max grade
            if max_ascent:
                session = db.query(ClimbingSession).filter(ClimbingSession.id == max_ascent.session_id).first()
                if session:
                    gym = db.query(Gym).filter(Gym.id == session.gym_id).first()
                    if gym:
                        max_grade_ever_gym = gym.name
        
        # Current max (last 30 days)
        recent_send_ascents = [a for a in send_ascents if a.session_id in month_session_ids]
        if recent_send_ascents:
            # Find the ascent with max grade in last 30 days
            current_max_ascent = None
            current_max_difficulty = 0
            for ascent in recent_send_ascents:
                grade = db.query(Grade).filter(Grade.id == ascent.grade_id).first()
                if grade and grade.relative_difficulty > current_max_difficulty:
                    current_max_difficulty = grade.relative_difficulty
                    current_max_ascent = ascent
                    current_max_grade = grade.label
            
            # Get gym name for current max
            if current_max_ascent:
                session = db.query(ClimbingSession).filter(ClimbingSession.id == current_max_ascent.session_id).first()
                if session:
                    gym = db.query(Gym).filter(Gym.id == session.gym_id).first()
                    if gym:
                        current_max_grade_gym = gym.name
    
    # Grade distribution (grouped by gym)
    grade_distribution = []
    if ascents:
        # Group by gym_id and grade_id
        grade_gym_counts = {}
        for ascent in ascents:
            # Get session to find gym
            session = db.query(ClimbingSession).filter(ClimbingSession.id == ascent.session_id).first()
            if not session:
                continue
                
            key = (ascent.grade_id, session.gym_id)
            if key not in grade_gym_counts:
                grade_gym_counts[key] = {"count": 0, "sends": 0, "flashes": 0}
            grade_gym_counts[key]["count"] += 1
            if ascent.status in [AscentStatus.SEND, AscentStatus.REPEAT, AscentStatus.FLASH]:
                grade_gym_counts[key]["sends"] += 1
            if ascent.status == AscentStatus.FLASH:
                grade_gym_counts[key]["flashes"] += 1
        
        for (grade_id, gym_id), counts in grade_gym_counts.items():
            grade = db.query(Grade).filter(Grade.id == grade_id).first()
            gym = db.query(Gym).filter(Gym.id == gym_id).first()
            if grade and gym:
                grade_distribution.append(GradeDistribution(
                    grade_label=grade.label,
                    gym_name=gym.name,
                    color_hex=grade.color_hex,
                    relative_difficulty=grade.relative_difficulty,
                    count=counts["count"],
                    sends=counts["sends"],
                    flashes=counts["flashes"]
                ))
        
        # Sort by gym name, then by difficulty
        grade_distribution.sort(key=lambda x: (x.gym_name, x.relative_difficulty))
    
    # Gym breakdown
    gym_breakdown = []
    gym_session_counts = {}
    gym_ascent_counts = {}
    
    for session in sessions:
        gid = session.gym_id
        gym_session_counts[gid] = gym_session_counts.get(gid, 0) + 1
        session_ascents = [a for a in ascents if a.session_id == session.id]
        gym_ascent_counts[gid] = gym_ascent_counts.get(gid, 0) + len(session_ascents)
    
    for gym_id in gym_session_counts:
        gym = db.query(Gym).filter(Gym.id == gym_id).first()
        if gym:
            gym_breakdown.append(GymStats(
                gym_id=gym_id,
                gym_name=gym.name,
                total_sessions=gym_session_counts[gym_id],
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
        week_ascents = [a for a in ascents if a.session_id in week_session_ids]
        week_unique_ascents = [a for a in week_ascents if a.status in [AscentStatus.SEND, AscentStatus.FLASH]]  # For graphs
        
        week_sends = [a for a in week_ascents if a.status in [AscentStatus.SEND, AscentStatus.REPEAT, AscentStatus.FLASH]]
        week_flashes = [a for a in week_ascents if a.status == AscentStatus.FLASH]
        
        max_sent = None
        max_diff = None
        if week_sends:
            grade_ids = [a.grade_id for a in week_sends]
            max_g = db.query(Grade).filter(Grade.id.in_(grade_ids)).order_by(desc(Grade.relative_difficulty)).first()
            if max_g:
                max_sent = max_g.label
                max_diff = max_g.relative_difficulty
        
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
        gym_breakdown=gym_breakdown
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
    
    sends = [a for a in ascents if a.status in [AscentStatus.SEND, AscentStatus.REPEAT, AscentStatus.FLASH]]
    flashes = [a for a in ascents if a.status == AscentStatus.FLASH]
    
    # Max grade this week
    max_grade = None
    if sends:
        grade_ids = [a.grade_id for a in sends]
        max_g = db.query(Grade).filter(Grade.id.in_(grade_ids)).order_by(desc(Grade.relative_difficulty)).first()
        if max_g:
            max_grade = max_g.label
    
    return {
        "sessions_this_week": len(sessions),
        "ascents_this_week": len(ascents),
        "sends_this_week": len(sends),
        "flashes_this_week": len(flashes),
        "max_grade_this_week": max_grade,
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
    
    # Monthly breakdown
    monthly_stats = []
    for i in range(12):
        month_end = today - timedelta(days=i * 30)
        month_start = month_end - timedelta(days=29)
        
        month_sessions = [s for s in sessions if month_start <= s.date <= month_end]
        month_session_ids = [s.id for s in month_sessions]
        month_ascents = [a for a in ascents if a.session_id in month_session_ids]
        month_unique_ascents = [a for a in month_ascents if a.status in [AscentStatus.SEND, AscentStatus.FLASH]]  # For graphs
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
    
    # Get stats for all users
    comparison = []
    for user_id in all_user_ids:
        user = db.query(User).filter(User.id == user_id).first()
        if not user:
            continue
        
        # Get sessions this month
        sessions = db.query(ClimbingSession).filter(
            ClimbingSession.user_id == user_id,
            ClimbingSession.date >= month_ago
        ).all()
        
        session_ids = [s.id for s in sessions]
        
        ascents = db.query(Ascent).filter(
            Ascent.session_id.in_(session_ids)
        ).all() if session_ids else []
        
        sends = [a for a in ascents if a.status in [AscentStatus.SEND, AscentStatus.REPEAT, AscentStatus.FLASH]]
        flashes = [a for a in ascents if a.status == AscentStatus.FLASH]
        
        # Max grade
        max_grade = None
        max_difficulty = 0
        if sends:
            grade_ids = [a.grade_id for a in sends]
            max_g = db.query(Grade).filter(Grade.id.in_(grade_ids)).order_by(desc(Grade.relative_difficulty)).first()
            if max_g:
                max_grade = max_g.label
                max_difficulty = max_g.relative_difficulty
        
        comparison.append({
            "user_id": user_id,
            "username": user.username,
            "is_current_user": user_id == current_user.id,
            "sessions": len(sessions),
            "ascents": len(ascents),
            "sends": len(sends),
            "flashes": len(flashes),
            "max_grade": max_grade,
            "max_difficulty": max_difficulty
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
    
    # Get users info
    users_info = {}
    for user_id in all_user_ids:
        user = db.query(User).filter(User.id == user_id).first()
        if user:
            users_info[user_id] = {
                "username": user.username,
                "is_current_user": user_id == current_user.id
            }
    
    # Get all gyms visited by users
    gym_ids = db.query(ClimbingSession.gym_id).filter(
        ClimbingSession.user_id.in_(all_user_ids)
    ).distinct().all()
    
    result = []
    
    for (gym_id,) in gym_ids:
        gym = db.query(Gym).filter(Gym.id == gym_id).first()
        if not gym:
            continue
        
        # Get grades for this gym, sorted by difficulty
        grades = db.query(Grade).filter(Grade.gym_id == gym_id).order_by(Grade.relative_difficulty).all()
        if not grades:
            continue
        
        # Build grade distribution per user
        grade_data = []
        for grade in grades:
            grade_entry = {
                "grade_id": grade.id,
                "label": grade.label,
                "color": grade.color_hex or "#666",
                "difficulty": grade.relative_difficulty,
                "users": []
            }
            
            for user_id in all_user_ids:
                if user_id not in users_info:
                    continue
                
                # Get sessions for this user at this gym
                session_query = db.query(ClimbingSession).filter(
                    ClimbingSession.user_id == user_id,
                    ClimbingSession.gym_id == gym_id
                )
                if date_filter:
                    session_query = session_query.filter(ClimbingSession.date >= date_filter)
                sessions = session_query.all()
                
                session_ids = [s.id for s in sessions]
                
                # Count sends for this grade
                sends_count = 0
                if session_ids:
                    sends_count = db.query(Ascent).filter(
                        Ascent.session_id.in_(session_ids),
                        Ascent.grade_id == grade.id,
                        Ascent.status.in_([AscentStatus.SEND, AscentStatus.REPEAT, AscentStatus.FLASH])
                    ).count()
                
                grade_entry["users"].append({
                    "user_id": user_id,
                    "username": users_info[user_id]["username"],
                    "is_current_user": users_info[user_id]["is_current_user"],
                    "sends": sends_count
                })
            
            grade_data.append(grade_entry)
        
        # Calculate totals per user for this gym
        user_totals = []
        for user_id in all_user_ids:
            if user_id not in users_info:
                continue
            total_sends = sum(
                next((u["sends"] for u in g["users"] if u["user_id"] == user_id), 0)
                for g in grade_data
            )
            user_totals.append({
                "user_id": user_id,
                "username": users_info[user_id]["username"],
                "is_current_user": users_info[user_id]["is_current_user"],
                "total_sends": total_sends
            })
        
        user_totals.sort(key=lambda x: x["total_sends"], reverse=True)
        for i, ut in enumerate(user_totals):
            ut["rank"] = i + 1
        
        result.append({
            "gym_id": gym_id,
            "gym_name": gym.name,
            "grades": grade_data,
            "user_totals": user_totals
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
    
    # Get unique gyms from all sessions
    gym_ids = db.query(ClimbingSession.gym_id).filter(
        ClimbingSession.user_id.in_(friend_ids)
    ).distinct().all()
    
    gyms = []
    for (gym_id,) in gym_ids:
        gym = db.query(Gym).filter(Gym.id == gym_id).first()
        if gym:
            gyms.append({"id": gym.id, "name": gym.name})
    
    return gyms


@router.get("/activity-calendar")
def get_activity_calendar(
    year: int = Query(None, description="Year to display (default: current year)"),
    month: int = Query(None, description="Month to display (1-12, default: current month)"),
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