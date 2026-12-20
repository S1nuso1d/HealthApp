from sqlalchemy import text
from sqlalchemy.orm import Session

from app.models.user import User


def lock_diary_owner(db: Session, user_id: int) -> None:
    """Serialize imports and idempotent writes, including the first insert for a key."""
    if db.get_bind().dialect.name == "sqlite":
        # SQLite ignores FOR UPDATE. Start a real write transaction before any
        # SAVEPOINT, even with sqlite3's legacy transaction control.
        db.execute(text("UPDATE users SET id = id WHERE 0"))
    db.query(User.id).filter(User.id == user_id).with_for_update().one()
