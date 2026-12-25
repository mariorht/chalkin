"""
Annual wrap ("Chalkin Wrapped") data.

Builds the whole year summary in one pass so the wrapped page can render every
slide from a single request. Everything is scoped to the current user; friend
comparisons only include accepted friendships and league data only includes
competitions the user actually took part in.
"""
from collections import Counter
from datetime import date
from typing import Optional

from sqlalchemy import func, or_
from sqlalchemy.orm import Session

from app.models.ascent import Ascent, AscentStatus
from app.models.board import Discipline
from app.models.competition import Competition, CompetitionStatus
from app.models.friendship import Friendship, FriendshipStatus
from app.models.grade import Grade
from app.models.gym import Gym
from app.models.session import Session as ClimbingSession
from app.models.user import User
from app.services import competition as comp_service

SEND_STATUSES = {AscentStatus.FLASH, AscentStatus.SEND, AscentStatus.REPEAT}
FLASH_STATUS = AscentStatus.FLASH

MONTH_NAMES = [
    "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
    "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre",
]
MONTH_SHORT = [
    "Ene", "Feb", "Mar", "Abr", "May", "Jun",
    "Jul", "Ago", "Sep", "Oct", "Nov", "Dic",
]


def _year_bounds(year: int) -> tuple[date, date]:
    return date(year, 1, 1), date(year, 12, 31)


def _resolve_year(db: Session, user: User, year: Optional[int]) -> int:
    """Use the requested year, or the latest year with activity.

    This keeps the dashboard link alive in January (it points at last year's
    wrap until the new year has sessions) and lets ``/wrapped`` work without a
    query string.
    """
    if year is not None:
        return year
    latest = (
        db.query(func.max(ClimbingSession.date))
        .filter(ClimbingSession.user_id == user.id)
        .scalar()
    )
    return latest.year if latest else date.today().year


def _status_value(status) -> str:
    return status.value if hasattr(status, "value") else str(status)


def _session_hours(sessions) -> int:
    """Approximate climbing hours from closed sessions.

    Sessions are capped at 24 h to avoid a forgotten session skewing the year.
    """
    seconds = 0.0
    for session in sessions:
        if not session.started_at or not session.ended_at:
            continue
        delta = (session.ended_at - session.started_at).total_seconds()
        if 0 < delta <= 24 * 3600:
            seconds += delta
    return int(round(seconds / 3600))


def _longest_week_streak(weeks: list[int]) -> int:
    """Longest run of consecutive ISO week numbers."""
    if not weeks:
        return 0
    ordered = sorted(set(weeks))
    best = current = 1
    for previous, week in zip(ordered, ordered[1:]):
        if week == previous + 1:
            current += 1
        else:
            current = 1
        best = max(best, current)
    return best


def _grade_payload(grade: Grade, stats: dict) -> dict:
    return {
        "grade_id": grade.id,
        "label": grade.label,
        "color_hex": grade.color_hex,
        "relative_difficulty": grade.relative_difficulty,
        "count": stats["count"],
        "sends": stats["sends"],
        "flashes": stats["flashes"],
    }


def summary(db: Session, user: User, year: Optional[int] = None) -> dict:
    """Light payload for the dashboard banner."""
    year = _resolve_year(db, user, year)
    start, end = _year_bounds(year)
    sessions = (
        db.query(ClimbingSession)
        .filter(
            ClimbingSession.user_id == user.id,
            ClimbingSession.date >= start,
            ClimbingSession.date <= end,
        )
        .all()
    )
    session_ids = [s.id for s in sessions]
    ascents = (
        db.query(Ascent)
        .join(Grade, Ascent.grade_id == Grade.id)
        .filter(
            Ascent.session_id.in_(session_ids),
            Grade.discipline == Discipline.BOULDER,
        )
        .all()
        if session_ids
        else []
    )
    blocks = sum(1 for a in ascents if a.status in SEND_STATUSES)

    max_grade = None
    if blocks:
        # Hardest grade actually sent this year
        row = (
            db.query(Grade)
            .join(Ascent, Ascent.grade_id == Grade.id)
            .filter(
                Ascent.session_id.in_(session_ids),
                Ascent.status.in_(SEND_STATUSES),
                Grade.discipline == Discipline.BOULDER,
            )
            .order_by(Grade.relative_difficulty.desc())
            .first()
        )
        max_grade = row.label if row else None

    gym_ids = {s.gym_id for s in sessions if s.gym_id}
    return {
        "year": year,
        "available": len(sessions) > 0,
        "sessions": len(sessions),
        "blocks": blocks,
        "hours": _session_hours(sessions),
        "gyms": len(gym_ids),
        "max_grade": max_grade,
    }


def build(db: Session, user: User, year: Optional[int] = None) -> dict:
    """Full wrapped payload for one user and calendar year."""
    year = _resolve_year(db, user, year)
    start, end = _year_bounds(year)

    sessions = (
        db.query(ClimbingSession)
        .filter(
            ClimbingSession.user_id == user.id,
            ClimbingSession.date >= start,
            ClimbingSession.date <= end,
        )
        .all()
    )
    sessions_by_id = {s.id: s for s in sessions}
    session_ids = list(sessions_by_id)

    rows = (
        db.query(Ascent, Grade)
        .join(Grade, Ascent.grade_id == Grade.id)
        .filter(
            Ascent.session_id.in_(session_ids),
            Grade.discipline == Discipline.BOULDER,
        )
        .all()
        if session_ids
        else []
    )

    # ---- status split -------------------------------------------------
    status_counts = Counter()
    blocks = 0
    for ascent, _grade in rows:
        key = _status_value(ascent.status)
        status_counts[key] += 1
        if ascent.status in SEND_STATUSES:
            blocks += 1
    flashes = status_counts.get("flash", 0)
    flash_pct = int(round(flashes / blocks * 100)) if blocks else 0

    # ---- grade aggregation --------------------------------------------
    # The wrap is colour-oriented, so grades are grouped by label across gyms
    # (two gyms may both have "Amarillo"). The most-used grade of each label
    # provides its colour and relative difficulty.
    raw_grades: dict[int, dict] = {}
    for ascent, grade in rows:
        bucket = raw_grades.setdefault(
            grade.id,
            {
                "grade": grade,
                "count": 0,
                "sends": 0,
                "flashes": 0,
                "send_dates": [],
            },
        )
        bucket["count"] += 1
        if ascent.status in SEND_STATUSES:
            bucket["sends"] += 1
            session = sessions_by_id.get(ascent.session_id)
            if session:
                bucket["send_dates"].append(session.date)
        if ascent.status == FLASH_STATUS:
            bucket["flashes"] += 1

    grouped: dict[str, dict] = {}
    for bucket in raw_grades.values():
        label = bucket["grade"].label
        entry = grouped.get(label)
        if entry is None:
            grouped[label] = {
                "grade": bucket["grade"],
                "representative_count": bucket["count"],
                "count": bucket["count"],
                "sends": bucket["sends"],
                "flashes": bucket["flashes"],
                "send_dates": list(bucket["send_dates"]),
            }
        else:
            entry["count"] += bucket["count"]
            entry["sends"] += bucket["sends"]
            entry["flashes"] += bucket["flashes"]
            entry["send_dates"].extend(bucket["send_dates"])
            if bucket["count"] > entry["representative_count"]:
                entry["grade"] = bucket["grade"]
                entry["representative_count"] = bucket["count"]

    grades = [
        _grade_payload(entry["grade"], entry)
        for entry in grouped.values()
    ]
    grades.sort(key=lambda g: (g["relative_difficulty"], g["label"]))

    top_grade = None
    if grades:
        best = max(grades, key=lambda g: (g["count"], g["relative_difficulty"]))
        top_grade = dict(best)

    sent_grades = [g for g in grades if g["sends"] > 0]

    hardest_grade = None
    if sent_grades:
        hardest = max(sent_grades, key=lambda g: (g["relative_difficulty"], g["sends"]))
        hardest_grade = dict(hardest)
        dates = grouped[hardest["label"]]["send_dates"]
        hardest_grade["first_date"] = min(dates).isoformat() if dates else None

    # Easiest grade actually sent this year (the starting point of the curve).
    first_grade = None
    if sent_grades:
        first = sent_grades[0]
        first_grade = dict(first)
        dates = grouped[first["label"]]["send_dates"]
        first_grade["first_date"] = min(dates).isoformat() if dates else None

    # Milestones for the progression curve: keep the easiest and hardest grade
    # and a few evenly spaced ones in between.
    progression = []
    if len(sent_grades) <= 6:
        progression = [dict(g) for g in sent_grades]
    elif sent_grades:
        indexes = {round(i * (len(sent_grades) - 1) / 5) for i in range(6)}
        progression = [dict(sent_grades[i]) for i in sorted(indexes)]

    # ---- months --------------------------------------------------------
    month_sessions = [0] * 12
    month_blocks = [0] * 12
    month_ascents = [0] * 12
    for session in sessions:
        month_sessions[session.date.month - 1] += 1
    for ascent, _grade in rows:
        session = sessions_by_id.get(ascent.session_id)
        if not session:
            continue
        month = session.date.month - 1
        month_ascents[month] += 1
        if ascent.status in SEND_STATUSES:
            month_blocks[month] += 1

    months = [
        {
            "month": i + 1,
            "name": MONTH_NAMES[i],
            "short": MONTH_SHORT[i],
            "sessions": month_sessions[i],
            "blocks": month_blocks[i],
            "ascents": month_ascents[i],
        }
        for i in range(12)
    ]

    best_month = None
    if blocks:
        best_index = max(
            range(12), key=lambda i: (month_blocks[i], month_sessions[i])
        )
        if month_blocks[best_index]:
            best_month = {
                "month": best_index + 1,
                "name": MONTH_NAMES[best_index],
                "blocks": month_blocks[best_index],
                "sessions": month_sessions[best_index],
            }

    blocks_by_day = Counter()
    for ascent, _grade in rows:
        if ascent.status in SEND_STATUSES:
            session = sessions_by_id.get(ascent.session_id)
            if session:
                blocks_by_day[session.date] += 1
    best_day = None
    if blocks_by_day:
        day, count = max(blocks_by_day.items(), key=lambda item: (item[1], item[0]))
        best_day = {"date": day.isoformat(), "blocks": count}

    # ---- gyms ----------------------------------------------------------
    gym_counts = Counter(s.gym_id for s in sessions if s.gym_id)
    gyms = []
    if gym_counts:
        gym_rows = (
            db.query(Gym)
            .filter(Gym.id.in_(list(gym_counts)))
            .all()
        )
        gym_by_id = {g.id: g for g in gym_rows}
        total_sessions = len(sessions) or 1
        for gym_id, count in gym_counts.most_common():
            gym = gym_by_id.get(gym_id)
            if not gym:
                continue
            gyms.append(
                {
                    "gym_id": gym_id,
                    "name": gym.name,
                    "sessions": count,
                    "share_pct": int(round(count / total_sessions * 100)),
                }
            )
    top_gym = gyms[0] if gyms else None

    # ---- consistency ---------------------------------------------------
    days_active = len({s.date for s in sessions})
    iso_weeks = date(year, 12, 28).isocalendar()[1]
    week_number_set = set()
    for s in sessions:
        iso_year, iso_week, _ = s.date.isocalendar()
        if iso_year == year:
            week_number_set.add(iso_week)
        elif iso_year < year:
            # Early Jan days belonging to previous ISO year map to week 1
            week_number_set.add(1)
        else:
            # Late Dec days belonging to next ISO year map to last week
            week_number_set.add(iso_weeks)
    week_numbers = sorted(week_number_set)

    # ---- tribe (accepted friends only) ---------------------------------
    tribe = _build_tribe(db, user, start, end)

    # ---- league --------------------------------------------------------
    league = _build_league(db, user, year)

    return {
        "year": year,
        "available": len(sessions) > 0,
        "user": {
            "username": user.username,
            "profile_picture": user.profile_picture,
        },
        "totals": {
            "sessions": len(sessions),
            "blocks": blocks,
            "ascents": len(rows),
            "hours": _session_hours(sessions),
            "gyms": len(gyms),
            "days_active": days_active,
            "weeks_active": len(week_numbers),
            "longest_streak": _longest_week_streak(week_numbers),
        },
        "status": {
            "flash": status_counts.get("flash", 0),
            "send": status_counts.get("send", 0),
            "repeat": status_counts.get("repeat", 0),
            "project": status_counts.get("project", 0),
            "attempt": status_counts.get("attempt", 0),
            "blocks": blocks,
            "flash_pct": flash_pct,
        },
        "top_gym": top_gym,
        "gyms": gyms,
        "top_grade": top_grade,
        "grade_distribution": grades,
        "hardest_grade": hardest_grade,
        "first_grade": first_grade,
        "progression": progression,
        "months": months,
        "best_month": best_month,
        "best_day": best_day,
        "active_weeks": week_numbers,
        "iso_weeks": iso_weeks,
        "tribe": tribe,
        "league": league,
    }


def _build_tribe(
    db: Session, user: User, start: date, end: date
) -> Optional[dict]:
    friendships = (
        db.query(Friendship)
        .filter(
            Friendship.status == FriendshipStatus.ACCEPTED,
            or_(
                Friendship.user_id == user.id,
                Friendship.friend_id == user.id,
            ),
        )
        .all()
    )
    friend_ids = []
    for friendship in friendships:
        friend_ids.append(
            friendship.friend_id
            if friendship.user_id == user.id
            else friendship.user_id
        )
    user_ids = [user.id] + friend_ids

    sessions = (
        db.query(ClimbingSession)
        .filter(
            ClimbingSession.user_id.in_(user_ids),
            ClimbingSession.date >= start,
            ClimbingSession.date <= end,
        )
        .all()
    )
    session_counts = Counter(s.user_id for s in sessions)

    block_rows = (
        db.query(ClimbingSession.user_id, func.count(Ascent.id))
        .join(Ascent, Ascent.session_id == ClimbingSession.id)
        .join(Grade, Ascent.grade_id == Grade.id)
        .filter(
            ClimbingSession.user_id.in_(user_ids),
            ClimbingSession.date >= start,
            ClimbingSession.date <= end,
            Ascent.status.in_(SEND_STATUSES),
            or_(Grade.discipline == Discipline.BOULDER, Grade.discipline.is_(None)),
        )
        .group_by(ClimbingSession.user_id)
        .all()
    )
    block_counts = {user_id: count for user_id, count in block_rows}

    users = db.query(User).filter(User.id.in_(user_ids)).all()
    users_by_id = {u.id: u for u in users}

    entries = []
    for user_id in user_ids:
        person = users_by_id.get(user_id)
        if not person:
            continue
        entries.append(
            {
                "user_id": user_id,
                "username": person.username,
                "profile_picture": person.profile_picture,
                "sessions": session_counts.get(user_id, 0),
                "blocks": block_counts.get(user_id, 0),
                "is_me": user_id == user.id,
            }
        )
    if len(entries) < 2:
        return None

    entries.sort(
        key=lambda e: (-e["blocks"], -e["sessions"], e["username"].lower())
    )
    for position, entry in enumerate(entries, start=1):
        entry["rank"] = position
    rank = next(
        (entry["rank"] for entry in entries if entry["is_me"]), None
    )

    # Show the top five and always keep the current user in the list.
    shown = entries[:5]
    if not any(entry["is_me"] for entry in shown):
        shown.append(next(e for e in entries if e["is_me"]))

    return {
        "entries": shown,
        "rank": rank,
        "total": len(entries),
    }


def _build_league(db: Session, user: User, year: int) -> Optional[dict]:
    start, end = _year_bounds(year)
    competitions = (
        db.query(Competition)
        .filter(
            Competition.status != CompetitionStatus.DRAFT,
            Competition.start_date <= end,
            Competition.end_date >= start,
        )
        .all()
    )
    if not competitions:
        return None

    participating = [
        competition
        for competition in competitions
        if user.id in comp_service.participants(db, competition.id)
    ]
    if not participating:
        return None

    competition = sorted(
        participating,
        key=lambda c: (c.end_date, c.start_date),
        reverse=True,
    )[0]

    data = comp_service.standings(db, competition)
    overall = data["overall"]
    weekly = data["weekly"]
    users = {
        u.id: u for u in comp_service.participant_users(db, competition.id)
    }

    entries = []
    for user_id, values in overall.items():
        person = users.get(user_id)
        if not person:
            continue
        entries.append(
            {
                "user_id": user_id,
                "username": person.username,
                "profile_picture": person.profile_picture,
                "points": values["points"],
                "scored_boulders": len(values["scored"]),
                "is_me": user_id == user.id,
            }
        )

    my_values = overall.get(user.id, {"points": 0, "scored": set()})
    if not any(entry["is_me"] for entry in entries):
        entries.append(
            {
                "user_id": user.id,
                "username": user.username,
                "profile_picture": user.profile_picture,
                "points": my_values["points"],
                "scored_boulders": len(my_values["scored"]),
                "is_me": True,
            }
        )

    entries.sort(
        key=lambda e: (-e["points"], -e["scored_boulders"], e["username"].lower())
    )
    my_rank = next(
        (i + 1 for i, entry in enumerate(entries) if entry["is_me"]), None
    )

    best_week = 0
    best_week_points = 0
    for week in range(1, competition.total_weeks + 1):
        points = weekly.get(week, {}).get(user.id, {}).get("points", 0)
        if points > best_week_points:
            best_week = week
            best_week_points = points

    gym = db.query(Gym).filter(Gym.id == competition.gym_id).first()
    return {
        "competition_id": competition.id,
        "name": competition.name,
        "gym_name": gym.name if gym else None,
        "rank": my_rank,
        "total_participants": len(entries),
        "points": my_values["points"],
        "scored_boulders": len(my_values["scored"]),
        "best_week": best_week or None,
        "best_week_points": best_week_points,
        "podium": entries[:3],
    }
