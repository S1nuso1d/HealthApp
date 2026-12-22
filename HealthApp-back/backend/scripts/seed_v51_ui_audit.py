"""Seed a disposable UI audit SQLite database. Never accepts an existing DB."""
import os
from datetime import datetime, timedelta, timezone
from pathlib import Path
import sys
import tempfile


EMAIL = "qa-v51@example.invalid"
PREFIX = "healthapp-v51-ui-"


def main() -> None:
    password = os.environ.get("HEALTHAPP_UI_AUDIT_PASSWORD", "")
    if not 12 <= len(password.encode("utf-8")) <= 72:
        raise SystemExit("Set HEALTHAPP_UI_AUDIT_PASSWORD to 12–72 UTF-8 bytes.")

    # A new random private temp directory is mandatory; neither DATABASE_URL
    # nor a caller-supplied path can direct writes to another database.
    root = Path(tempfile.mkdtemp(prefix=PREFIX)).resolve()
    if root.parent != Path(tempfile.gettempdir()).resolve():
        raise SystemExit("Refusing to seed outside the system temp directory.")
    database = root / "qa.db"
    with database.open("xb"):
        pass

    os.environ.update(
        PYTHON_DOTENV_DISABLED="1",
        APP_ENV="dev",
        DATABASE_URL=f"sqlite:///{database.as_posix()}",
        LLM_ENABLED="false",
        AI_FALLBACK_ENABLED="false",
        LLM_API_KEY="",
        BREVO_API_KEY="",
        SMTP_HOST="",
        SMTP_USER="",
        SMTP_PASSWORD="",
        FATSECRET_CONSUMER_KEY="",
        FATSECRET_CONSUMER_SECRET="",
    )
    sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

    from app.core.security import get_password_hash, verify_password
    from app.db.database import Base, SessionLocal, engine
    from app.models import ActivityRecord, HydrationRecord, MealRecord, SleepRecord, User, UserProfile

    Base.metadata.create_all(engine)
    anchor = datetime.now(timezone.utc).replace(minute=0, second=0, microsecond=0)
    with SessionLocal.begin() as session:
        user = User(email=EMAIL, hashed_password=get_password_hash(password), is_active=True)
        session.add(user)
        session.flush()
        user_id = user.id
        if not verify_password(password, user.hashed_password):
            raise RuntimeError("QA login hash validation failed.")
        session.add(UserProfile(
            user_id=user_id, first_name="Тестовый", last_name="Профиль",
            nickname="qa-v51", age=32, height_cm=172, weight_kg=69,
            onboarding_completed=True, target_daily_calories=2100,
            target_protein_g=120, target_fat_g=70, target_carbs_g=248,
            target_sleep_hours=8, target_water_ml=2000, target_steps=9000,
        ))
        for i in range(7):
            day = anchor - timedelta(days=i)
            hours = 7 + i / 4
            session.add_all([
                SleepRecord(
                    user_id=user_id, sleep_start=day - timedelta(hours=hours + 3),
                    sleep_end=day - timedelta(hours=3), duration_hours=hours,
                    quality_score=65 + i * 4, deep_sleep_minutes=75 + i * 3,
                    rem_sleep_minutes=95 + i * 2, source="manual",
                ),
                MealRecord(
                    user_id=user_id, meal_type="breakfast", name="Овсянка с ягодами",
                    meal_time=day - timedelta(hours=2), calories=385 + 12 * i,
                    protein_g=17, fat_g=12, carbs_g=52 + 3 * i, portion_g=260,
                    source="manual",
                ),
                HydrationRecord(
                    user_id=user_id, amount_ml=250 + 100 * i, drink_type="water",
                    record_time=day - timedelta(hours=1), source="manual",
                ),
                ActivityRecord(
                    user_id=user_id, activity_type="walk", start_time=day - timedelta(minutes=45),
                    end_time=day, duration_minutes=45, steps=4200 + 500 * i,
                    distance_km=3.1 + 0.3 * i, source="manual",
                ),
            ])

    with SessionLocal() as session:
        if session.query(UserProfile).filter_by(user_id=user_id, onboarding_completed=True).count() != 1:
            raise RuntimeError("QA profile verification failed.")
        for model in (ActivityRecord, HydrationRecord, MealRecord, SleepRecord):
            if session.query(model).filter_by(user_id=user_id).count() != 7:
                raise RuntimeError(f"QA seed verification failed: {model.__name__}.")

    engine.dispose()
    print(f"DATABASE_URL=sqlite:///{database.as_posix()}")
    print(f"QA account: {EMAIL}; verified profile and 7 records per diary.")


if __name__ == "__main__":
    main()
