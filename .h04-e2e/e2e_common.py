from __future__ import annotations

import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
BACKEND = Path(__file__).resolve().parents[1] / "HealthApp-back" / "backend"
DB_PATH = ROOT / "healthapp-e2e.sqlite3"

if str(BACKEND) not in sys.path:
    sys.path.insert(0, str(BACKEND))


def configure() -> None:
    """Point a dev app instance at an isolated SQLite database."""
    from app.core.config import settings

    ROOT.mkdir(parents=True, exist_ok=True)
    settings.APP_ENV = "dev"
    settings.DATABASE_URL = f"sqlite:///{DB_PATH.as_posix()}"
    settings.SECRET_KEY = "healthapp-e2e-only-secret-key-2026-12-20-long"
    settings.RATE_LIMIT_ENABLED = False
    settings.AVATAR_DIR_PATH = ROOT / "avatars"
    settings.FOOD_IMAGES_DIR_PATH = ROOT / "food-images"

