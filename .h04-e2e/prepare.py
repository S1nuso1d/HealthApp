from __future__ import annotations

import json
from pathlib import Path

import requests

from e2e_common import configure

configure()

from app.core.security import get_password_hash  # noqa: E402
from app.db.database import Base, SessionLocal, engine  # noqa: E402
from app.models.profile import UserProfile  # noqa: E402
from app.models.user import User  # noqa: E402


BASE_URL = "http://127.0.0.1:18001"
PASSWORD = "HealthApp-E2E-2026!"
USERS = {
    "owner": "healthapp.e2e.owner@example.test",
    "admin": "healthapp.e2e.admin@example.test",
    "moderator": "healthapp.e2e.moderator@example.test",
    "member": "healthapp.e2e.member@example.test",
    "outsider": "healthapp.e2e.outsider@example.test",
}


def seed_users() -> None:
    Base.metadata.create_all(bind=engine)
    with SessionLocal() as db:
        for role, email in USERS.items():
            user = db.query(User).filter(User.email == email).first()
            if user is None:
                user = User(email=email, hashed_password=get_password_hash(PASSWORD), is_active=True)
                db.add(user)
                db.flush()
            profile = db.query(UserProfile).filter(UserProfile.user_id == user.id).first()
            if profile is None:
                profile = UserProfile(user_id=user.id)
                db.add(profile)
            profile.first_name = role.title()
            profile.last_name = "E2E"
            profile.nickname = f"e2e_{role}"
            profile.age = 30
            profile.birth_date = "1996-01-01"
            profile.height_cm = 180
            profile.weight_kg = 80
            profile.goal = "improve_energy"
            profile.activity_level = "medium"
            profile.target_sleep_hours = 8
            profile.target_water_ml = 2500
            profile.target_steps = 8000
            profile.onboarding_completed = True
        db.commit()


def login(email: str) -> dict[str, str]:
    response = requests.post(
        f"{BASE_URL}/auth/login",
        data={"username": email, "password": PASSWORD},
        timeout=10,
    )
    response.raise_for_status()
    token = response.json()["access_token"]
    return {"Authorization": f"Bearer {token}"}


def request(method: str, path: str, headers: dict[str, str], **kwargs):
    response = requests.request(method, f"{BASE_URL}{path}", headers=headers, timeout=10, **kwargs)
    if not 200 <= response.status_code < 300:
        raise RuntimeError(f"{method} {path}: {response.status_code} {response.text}")
    return response


def main() -> None:
    seed_users()
    sessions = {role: login(email) for role, email in USERS.items()}
    with SessionLocal() as db:
        user_ids = {
            role: db.query(User).filter(User.email == email).one().id
            for role, email in USERS.items()
        }
    owner = sessions["owner"]
    current_profile = request("GET", "/profile/me", owner).json()
    profile_update = request(
        "PUT",
        "/profile/me",
        owner,
        json={
            "first_name": "Owner",
            "last_name": "E2E",
            "nickname": "e2e_owner_updated",
            "age": current_profile.get("age", 30),
            "height_cm": current_profile.get("height_cm", 180),
            "weight_kg": current_profile.get("weight_kg", 80),
            "goal": current_profile.get("goal", "improve_energy"),
            "activity_level": current_profile.get("activity_level", "medium"),
            "target_sleep_hours": 8,
            "target_water_ml": 2500,
            "target_steps": 8000,
            "onboarding_completed": True,
        },
    ).json()
    reopened_profile = request("GET", "/profile/me", owner).json()
    if reopened_profile.get("nickname") != profile_update.get("nickname"):
        raise RuntimeError("Profile update was not persisted in the isolated backend")
    club = request(
        "POST",
        "/social/clubs",
        owner,
        json={
            "name": "HealthApp E2E Community",
            "description": "Disposable isolated acceptance community",
            "visibility": "private",
            "comments_enabled": True,
            "posting_policy": "admins_moderators",
            "allowed_reactions": ["👍", "❤️", "🔥"],
        },
    ).json()
    club_id = club["id"]

    for role in ("admin", "moderator", "member"):
        result = request("POST", f"/social/clubs/{club_id}/join", sessions[role]).json()
        if result.get("status") == "pending":
            pending = request("GET", f"/social/clubs/{club_id}/join-requests", owner).json()
            request_id = next(item["id"] for item in pending if item["user"]["user_id"] == user_ids[role])
            request("POST", f"/social/clubs/{club_id}/join-requests/{request_id}/approve", owner)

    request("PATCH", f"/social/clubs/{club_id}/members/{user_ids['admin']}", owner, json={"role": "admin"})
    request("PATCH", f"/social/clubs/{club_id}/members/{user_ids['moderator']}", owner, json={"role": "moderator"})

    post = request(
        "POST",
        f"/social/clubs/{club_id}/posts",
        sessions["admin"],
        json={"post_type": "discussion", "body": "E2E administrative post"},
    ).json()
    post_id = post["id"]
    comment = request(
        "POST",
        f"/social/clubs/{club_id}/posts/{post_id}/comments",
        sessions["member"],
        json={"text": "E2E comment"},
    ).json()
    request(
        "POST",
        f"/social/clubs/{club_id}/posts/{post_id}/reactions",
        sessions["member"],
        json={"emoji": "👍"},
    )
    request(
        "POST",
        f"/social/clubs/{club_id}/members/{user_ids['member']}/restrictions",
        owner,
        json={"restriction_type": "mute", "reason": "E2E moderation"},
    )
    request(
        "POST",
        f"/social/clubs/{club_id}/reports",
        sessions["member"],
        json={"target_type": "post", "target_id": post_id, "reason": "spam", "description": "E2E report"},
    )
    reports = request("GET", f"/social/clubs/{club_id}/reports", owner).json()
    request(
        "PATCH",
        f"/social/clubs/{club_id}/reports/{reports[0]['id']}",
        owner,
        json={"status": "reviewed", "review_note": "E2E reviewed"},
    )
    restrictions = request("GET", f"/social/clubs/{club_id}/restrictions", owner).json()
    mute = next(item for item in restrictions if item["restriction_type"] == "mute" and item["user_id"] == user_ids["member"])
    request("DELETE", f"/social/clubs/{club_id}/members/{user_ids['member']}/restrictions/{mute['id']}", owner)
    request("POST", f"/social/clubs/{club_id}/owner-transfer", owner, json={"user_id": user_ids["admin"]})
    audit = request("GET", f"/social/clubs/{club_id}/audit-log", sessions["admin"]).json()

    output = {
        "base_url": BASE_URL,
        "package": "com.healthapp.android.e2e",
        "community_id": club_id,
        "owner_email": USERS["owner"],
        "admin_email": USERS["admin"],
        "password": PASSWORD,
        "post_id": post_id,
        "comment_id": comment["id"],
        "audit_events": len(audit),
        "users": USERS,
    }
    (Path(__file__).resolve().parent / "session.json").write_text(
        json.dumps(output, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    print(json.dumps({k: v for k, v in output.items() if k != "password"}, ensure_ascii=False))


if __name__ == "__main__":
    main()

