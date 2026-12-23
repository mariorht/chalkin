"""
Tests for achievements catalog, evaluation, DB persistence, visibility,
write hooks, and Web/Android icon parity.
"""
from datetime import date, datetime, timedelta
from pathlib import Path
import re

from app.core.security import create_access_token
from app.models.achievement import UserAchievement
from app.models.ascent import Ascent, AscentStatus
from app.models.board import BoardType, Discipline
from app.models.competition import Competition, CompetitionStatus
from app.models.friendship import Friendship, FriendshipStatus
from app.models.grade import Grade
from app.models.sense_rep import SenseRep
from app.models.session import ActivityType, Session as ClimbingSession
from app.models.session_exercise import SessionExercise
from app.services.achievements import (
    ACHIEVEMENTS,
    CATEGORIES,
    CATEGORY_BY_ID,
    get_user_achievements,
)


def _headers_for(user):
    token = create_access_token(data={"sub": str(user.id)})
    return {"Authorization": f"Bearer {token}"}


def test_catalog_integrity_and_cross_platform_icon_parity():
    assert len(CATEGORIES) == 8
    assert len(ACHIEVEMENTS) == 38

    keys = [a.key for a in ACHIEVEMENTS]
    assert len(keys) == len(set(keys)), "Duplicate achievement keys"

    for a in ACHIEVEMENTS:
        assert a.category in CATEGORY_BY_ID
        assert a.kind in ("single", "tiered")
        thresholds = [t.threshold for t in a.tiers]
        assert thresholds == sorted(thresholds) and len(set(thresholds)) == len(thresholds)
        if a.kind == "single":
            assert len(a.tiers) == 1
        else:
            assert 2 <= len(a.tiers) <= 4

    root = Path(__file__).resolve().parents[1]
    medals_js = (root / "src/app/static/js/medals.js").read_text(encoding="utf-8")
    medal_kt = (
        root / "android/app/src/main/java/es/chalkin/app/ui/achievements/ChalkinMedal.kt"
    ).read_text(encoding="utf-8")

    js_icons = set(re.findall(r"^\s+([a-zA-Z0-9_]+):\s*'<", medals_js, re.MULTILINE))
    kt_icons = set(re.findall(r'^\s+"([a-zA-Z0-9_]+)"\s+to\s+listOf', medal_kt, re.MULTILINE))

    needed = {a.icon for a in ACHIEVEMENTS}
    assert needed.issubset(js_icons), f"Missing icons in medals.js: {needed - js_icons}"
    assert needed.issubset(kt_icons), f"Missing icons in ChalkinMedal.kt: {needed - kt_icons}"


def test_achievements_visibility_self_friend_stranger(
    client, db, test_user, create_user, auth_headers
):
    friend = create_user("friend_ach", "friend_ach@example.com", "pass12345")
    stranger = create_user("stranger_ach", "stranger_ach@example.com", "pass12345")
    pending = create_user("pending_ach", "pending_ach@example.com", "pass12345")

    db.add_all([
        Friendship(user_id=test_user.id, friend_id=friend.id, status=FriendshipStatus.ACCEPTED),
        Friendship(user_id=test_user.id, friend_id=pending.id, status=FriendshipStatus.PENDING),
    ])
    db.commit()

    # Self via /me and /users/{id}
    r_me = client.get("/api/achievements/me", headers=auth_headers)
    assert r_me.status_code == 200
    assert r_me.json()["total_count"] == 38

    r_self = client.get(f"/api/achievements/users/{test_user.id}", headers=auth_headers)
    assert r_self.status_code == 200

    # Accepted friend allowed
    r_friend = client.get(f"/api/achievements/users/{friend.id}", headers=auth_headers)
    assert r_friend.status_code == 200
    assert r_friend.json()["user_id"] == friend.id

    # Stranger & pending denied
    assert client.get(f"/api/achievements/users/{stranger.id}", headers=auth_headers).status_code == 403
    assert client.get(f"/api/achievements/users/{pending.id}", headers=auth_headers).status_code == 403
    assert client.get("/api/achievements/users/999999", headers=auth_headers).status_code == 404


def test_persists_unlocked_at_and_never_overwrites(db, test_user, test_gym):
    # Configure profile_ready
    test_user.profile_picture = "/data/uploads/profiles/pic.png"
    test_user.home_gym_id = test_gym.id
    test_user.updated_at = datetime(2026, 2, 10, 15, 30, 0)
    db.commit()

    res1 = get_user_achievements(db, test_user)
    pr1 = next(a for a in res1.achievements if a.key == "profile_ready")
    assert pr1.unlocked_tier == 1
    assert pr1.display_tier == "single"
    assert pr1.unlocked_at == datetime(2026, 2, 10, 15, 30, 0)

    row = (
        db.query(UserAchievement)
        .filter_by(user_id=test_user.id, achievement_key="profile_ready", tier=1)
        .first()
    )
    assert row is not None
    assert row.unlocked_at == datetime(2026, 2, 10, 15, 30, 0)

    # Even if profile picture is later removed, the persisted unlock remains intact
    test_user.profile_picture = None
    db.commit()

    res2 = get_user_achievements(db, test_user)
    pr2 = next(a for a in res2.achievements if a.key == "profile_ready")
    assert pr2.unlocked_tier == 1
    assert pr2.unlocked_at == datetime(2026, 2, 10, 15, 30, 0)


def test_volume_flashes_consistency_and_unique_sends_rule(
    db, test_user, test_gym, test_grades
):
    # Create 4 consecutive Monday sessions + comeback gap of 35 days + 3 days in one week
    base = date(2026, 1, 5)  # Monday
    s1 = ClimbingSession(user_id=test_user.id, gym_id=test_gym.id, date=base)
    s2 = ClimbingSession(user_id=test_user.id, gym_id=test_gym.id, date=base + timedelta(days=7))
    s3 = ClimbingSession(user_id=test_user.id, gym_id=test_gym.id, date=base + timedelta(days=14))
    s4 = ClimbingSession(user_id=test_user.id, gym_id=test_gym.id, date=base + timedelta(days=21))
    # Same ISO week as s4: Wed + Sat (3 distinct days -> full_week, plus Sat -> weekend)
    s4b = ClimbingSession(user_id=test_user.id, gym_id=test_gym.id, date=base + timedelta(days=23))
    s4c = ClimbingSession(user_id=test_user.id, gym_id=test_gym.id, date=base + timedelta(days=26))  # Saturday
    # Comeback after 35 days
    s5 = ClimbingSession(user_id=test_user.id, gym_id=test_gym.id, date=base + timedelta(days=61))
    db.add_all([s1, s2, s3, s4, s4b, s4c, s5])
    db.commit()

    # In s1: 10 unique sends (4 FLASH + 6 SEND) + 5 REPEAT + 2 PROJECT = 17 total blocks
    ascents = (
        [Ascent(session_id=s1.id, grade_id=test_grades[0].id, status=AscentStatus.FLASH) for _ in range(4)]
        + [Ascent(session_id=s1.id, grade_id=test_grades[1].id, status=AscentStatus.SEND) for _ in range(6)]
        + [Ascent(session_id=s1.id, grade_id=test_grades[0].id, status=AscentStatus.REPEAT) for _ in range(5)]
        + [Ascent(session_id=s1.id, grade_id=test_grades[2].id, status=AscentStatus.PROJECT) for _ in range(2)]
    )
    db.add_all(ascents)
    db.commit()

    res = get_user_achievements(db, test_user, today=date(2026, 6, 1))
    by_key = {a.key: a for a in res.achievements}

    assert by_key["first_session"].unlocked_tier == 1
    assert by_key["first_session"].unlocked_at.date() == base
    # Repeats & projects must NOT count toward hands_on_rock (only 10 sends)
    assert by_key["hands_on_rock"].current_value == 10
    assert by_key["hands_on_rock"].unlocked_tier == 0
    assert by_key["double_digit"].unlocked_tier == 1
    assert by_key["marathon_session"].unlocked_tier == 1  # 17 >= 15
    assert by_key["marathon_session"].display_tier == "t1"
    assert by_key["first_flash"].unlocked_tier == 1
    assert by_key["flash_streak"].unlocked_tier == 1  # 4 >= 3
    assert by_key["warming_up"].unlocked_tier == 1  # 4 consecutive ISO weeks
    assert by_key["full_week"].unlocked_tier == 1  # 3 distinct days in week 4
    assert by_key["comeback"].unlocked_tier == 1  # 35 days gap >= 30
    assert by_key["comeback"].unlocked_at.date() == base + timedelta(days=61)
    # s4c (base+26) and s5 (base+61 = base+26+35) are both Saturdays
    assert by_key["weekend_warrior"].current_value == 2


def test_exploration_disciplines_training_sense_leagues_and_anniversary(
    db, test_user, test_gym, create_gym, test_grades
):
    gym2 = create_gym("Gym 2", "City B")
    gym3 = create_gym("Gym 3", "City C")

    rope_grade = Grade(
        gym_id=test_gym.id,
        label="6a",
        relative_difficulty=4.0,
        order=1,
        discipline=Discipline.ROPE,
    )
    b_kilter = Grade(
        gym_id=test_gym.id,
        label="V3",
        relative_difficulty=4.0,
        order=1,
        discipline=Discipline.BOARD,
        board_type=BoardType.KILTER,
    )
    b_moon = Grade(
        gym_id=test_gym.id,
        label="6B",
        relative_difficulty=5.0,
        order=2,
        discipline=Discipline.BOARD,
        board_type=BoardType.MOONBOARD,
    )
    b_tension = Grade(
        gym_id=test_gym.id,
        label="V4",
        relative_difficulty=5.0,
        order=3,
        discipline=Discipline.BOARD,
        board_type=BoardType.TENSION,
    )
    comp1 = Competition(
        gym_id=test_gym.id,
        name="Liga 1",
        start_date=date(2025, 1, 1),
        end_date=date(2025, 3, 1),
        status=CompetitionStatus.FINISHED,
    )
    comp2 = Competition(
        gym_id=test_gym.id,
        name="Liga 2",
        start_date=date(2025, 9, 1),
        end_date=date(2025, 12, 1),
        status=CompetitionStatus.FINISHED,
    )
    db.add_all([rope_grade, b_kilter, b_moon, b_tension, comp1, comp2])
    db.commit()

    # Visit gym1 -> gym2 (same week) -> gym1 (return_to_origin) -> gym3 -> home session
    s1 = ClimbingSession(user_id=test_user.id, gym_id=test_gym.id, date=date(2025, 1, 6))
    s2 = ClimbingSession(user_id=test_user.id, gym_id=gym2.id, date=date(2025, 1, 8))
    s3 = ClimbingSession(user_id=test_user.id, gym_id=test_gym.id, date=date(2025, 1, 15))
    s4 = ClimbingSession(user_id=test_user.id, gym_id=gym3.id, date=date(2025, 9, 10))
    s_home = ClimbingSession(
        user_id=test_user.id,
        gym_id=None,
        activity_type=ActivityType.HOME,
        date=date(2025, 10, 1),
    )
    db.add_all([s1, s2, s3, s4, s_home])
    db.commit()

    # Polyvalent (boulder + rope + 3 boards within 30 days) + 5 league sends in s1 + comp2 in s4
    db.add_all([
        Ascent(session_id=s1.id, grade_id=test_grades[0].id, status=AscentStatus.SEND, competition_id=comp1.id),
        Ascent(session_id=s1.id, grade_id=test_grades[0].id, status=AscentStatus.FLASH, competition_id=comp1.id),
        Ascent(session_id=s1.id, grade_id=test_grades[0].id, status=AscentStatus.SEND, competition_id=comp1.id),
        Ascent(session_id=s1.id, grade_id=test_grades[0].id, status=AscentStatus.SEND, competition_id=comp1.id),
        Ascent(session_id=s1.id, grade_id=test_grades[0].id, status=AscentStatus.SEND, competition_id=comp1.id),
        Ascent(session_id=s1.id, grade_id=rope_grade.id, status=AscentStatus.SEND),
        Ascent(session_id=s3.id, grade_id=b_kilter.id, status=AscentStatus.SEND, board_type=BoardType.KILTER),
        Ascent(session_id=s3.id, grade_id=b_moon.id, status=AscentStatus.FLASH, board_type=BoardType.MOONBOARD),
        Ascent(session_id=s3.id, grade_id=b_tension.id, status=AscentStatus.SEND, board_type=BoardType.TENSION),
        Ascent(session_id=s4.id, grade_id=test_grades[0].id, status=AscentStatus.SEND, competition_id=comp2.id),
    ])

    # Exercise in s1 (complete_session) + 1h work in s_home + 1 Sense rep
    ex1 = SessionExercise(session_id=s1.id, exercise_type="pullups", sets=3, reps="8")
    ex2 = SessionExercise(session_id=s_home.id, exercise_type="fingerboard", actual_work_seconds=3600)
    db.add_all([ex1, ex2])
    db.commit()

    db.add(SenseRep(exercise_id=ex2.id, session_id=s_home.id, peak_force_kg=42.5, source="sense"))
    db.commit()

    # Evaluate on 2026-01-10 -> > 1 year since 2025-01-06
    res = get_user_achievements(db, test_user, today=date(2026, 1, 10))
    by_key = {a.key: a for a in res.achievements}

    assert by_key["explorer"].unlocked_tier == 1  # 3 gyms
    assert by_key["weekly_tourist"].unlocked_tier == 1
    assert by_key["return_to_origin"].unlocked_tier == 1
    assert by_key["also_rope"].unlocked_tier == 1
    assert by_key["also_board"].unlocked_tier == 1
    assert by_key["know_the_boards"].unlocked_tier == 1
    assert by_key["polyvalent"].unlocked_tier == 1
    assert by_key["train_at_home"].unlocked_tier == 1
    assert by_key["first_routine"].unlocked_tier == 1
    assert by_key["complete_session"].unlocked_tier == 1
    assert by_key["accumulated_work"].unlocked_tier == 1
    assert by_key["first_sense_rep"].unlocked_tier == 1
    assert by_key["first_league_point"].unlocked_tier == 1
    assert by_key["league_week"].unlocked_tier == 1
    assert by_key["league_veteran"].unlocked_tier == 1  # 2 competitions
    assert by_key["chalkin_anniversary"].unlocked_tier == 1
    assert by_key["chalkin_anniversary"].unlocked_at.date() == date(2026, 1, 6)


def test_write_hooks_and_web_page_route(client, db, test_user, create_user, test_gym, auth_headers):
    # Web template served
    assert client.get("/achievements").status_code == 200

    # Creating a session via API eagerly persists first_session in user_achievements
    r = client.post("/api/sessions", json={"gym_id": test_gym.id}, headers=auth_headers)
    assert r.status_code == 201
    row = (
        db.query(UserAchievement)
        .filter_by(user_id=test_user.id, achievement_key="first_session", tier=1)
        .first()
    )
    assert row is not None

    # Accepting a friendship unlocks rope_team for BOTH users
    other = create_user("buddy", "buddy@example.com", "pass12345")
    req = client.post("/api/social/friends", json={"friend_id": other.id}, headers=auth_headers)
    assert req.status_code == 201
    req_id = req.json()["id"]
    acc = client.post(
        f"/api/social/friends/requests/{req_id}/accept",
        headers=_headers_for(other),
    )
    assert acc.status_code == 200
    assert (
        db.query(UserAchievement)
        .filter_by(user_id=test_user.id, achievement_key="rope_team", tier=1)
        .first()
        is not None
    )
    assert (
        db.query(UserAchievement)
        .filter_by(user_id=other.id, achievement_key="rope_team", tier=1)
        .first()
        is not None
    )


def test_unseen_notifications_deduplication_and_mark_seen(
    client, db, test_user, test_gym, test_grades, auth_headers
):
    from app.services.achievements import backfill_all_users

    # Create a session with 26 ascents -> unlocks marathon_session tier 1 (15) AND tier 2 (25)
    s = ClimbingSession(user_id=test_user.id, gym_id=test_gym.id, date=date(2026, 3, 1))
    db.add(s)
    db.commit()
    db.add_all([
        Ascent(session_id=s.id, grade_id=test_grades[0].id, status=AscentStatus.SEND)
        for _ in range(26)
    ])
    db.commit()

    # Backfill leaves seen_at=NULL so user gets notified on next open
    summary = backfill_all_users(db, mark_seen=False)
    assert summary[test_user.id] >= 4

    r_unseen = client.get("/api/achievements/unseen", headers=auth_headers)
    assert r_unseen.status_code == 200
    unlocks = r_unseen.json()["unlocks"]
    keys = [u["key"] for u in unlocks]
    # Deduplicated: marathon_session appears ONCE at its highest unlocked tier (tier 2)
    assert keys.count("marathon_session") == 1
    ms = next(u for u in unlocks if u["key"] == "marathon_session")
    assert ms["tier"] == 2
    assert ms["display_tier"] == "t2"

    # Mark shown unlocks as seen -> lower unseen tiers of same key are also marked seen
    ids = [u["id"] for u in unlocks]
    r_mark = client.post("/api/achievements/mark-seen", json={"ids": ids}, headers=auth_headers)
    assert r_mark.status_code == 204

    r_after = client.get("/api/achievements/unseen", headers=auth_headers)
    assert r_after.status_code == 200
    assert r_after.json()["unlocks"] == []

    # Verify zero rows remain unseen in DB (including marathon_session tier 1)
    still_unseen = (
        db.query(UserAchievement)
        .filter(UserAchievement.user_id == test_user.id, UserAchievement.seen_at.is_(None))
        .count()
    )
    assert still_unseen == 0

