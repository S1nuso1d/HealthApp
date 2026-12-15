"""One-off: keep only test@test.com, delete all other users and related data."""

from __future__ import annotations

import sys
from pathlib import Path

BACKEND_ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(BACKEND_ROOT))

from app.db.database import SessionLocal
from app.models.pending_registration import PendingRegistration
from app.models.user import User
from app.services.account_deletion import delete_user_and_related_data

KEEP_EMAIL = "test@test.com"


def main() -> None:
    db = SessionLocal()
    try:
        keep = db.query(User).filter(User.email == KEEP_EMAIL).first()
        if not keep:
            print(f"WARNING: {KEEP_EMAIL} not found — will delete everyone.")
        else:
            print(f"KEEP id={keep.id} email={keep.email}")

        victims = (
            db.query(User)
            .filter(User.email != KEEP_EMAIL)
            .order_by(User.id)
            .all()
        )
        print(f"To delete: {len(victims)} user(s)")
        for u in victims:
            print(f"  - id={u.id} email={u.email}")
            delete_user_and_related_data(db, u.id)

        pending = (
            db.query(PendingRegistration)
            .filter(PendingRegistration.email != KEEP_EMAIL)
            .all()
        )
        for p in pending:
            print(f"  - pending registration {p.email}")
            db.delete(p)
        if pending:
            db.commit()

        remaining = db.query(User).order_by(User.id).all()
        print("Remaining users:")
        for u in remaining:
            print(f"  id={u.id} email={u.email}")
    finally:
        db.close()


if __name__ == "__main__":
    main()
