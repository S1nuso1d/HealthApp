from datetime import datetime

import pytest

from app.api import data_import, sleep
from app.core.security import create_access_token
from app.db.diary_lock import lock_diary_owner
from app.models.sleep import SleepRecord


SLEEP = {"sleep_start": "2025-01-03T01:00:00", "sleep_end": "2025-01-03T08:00:00"}


def headers(user):
    return {"Authorization": f"Bearer {create_access_token({'sub': str(user.id)})}"}


@pytest.mark.parametrize("writer", ["create", "update", "legacy-batch", "legacy-csv"])
def test_sleep_writer_locks_owner_before_checking_overlap(client, test_user, db_session, monkeypatch, writer):
    owner = test_user.id
    calls = []

    def lock(db, user_id):
        assert user_id == owner
        calls.append("lock")
        lock_diary_owner(db, user_id)

    def verify(db, user_id, payload, exclude_id=None):
        assert user_id == owner
        calls.append("overlap")

    module = sleep if writer in ("create", "update") else data_import
    monkeypatch.setattr(module, "lock_diary_owner", lock, raising=False)
    monkeypatch.setattr(module, "ensure_no_sleep_overlap", verify, raising=False)
    if writer == "create":
        response = client.post("/sleep/", json=SLEEP, headers=headers(test_user))
    elif writer == "update":
        row = SleepRecord(user_id=owner, sleep_start=datetime(2025, 1, 2, 1),
                          sleep_end=datetime(2025, 1, 2, 8), duration_hours=7)
        db_session.add(row)
        db_session.commit()
        response = client.put(f"/sleep/{row.id}", json=SLEEP, headers=headers(test_user))
    elif writer == "legacy-batch":
        response = client.post("/import/batch", json={"sleeps": [SLEEP]}, headers=headers(test_user))
    else:
        response = client.post("/import/csv", json={"text": "sleep;2025-01-03T01:00:00;2025-01-03T08:00:00"},
                               headers=headers(test_user))
    assert response.status_code == 200, response.text
    assert calls == ["lock", "overlap"]


def test_delete_acquires_the_same_owner_lock(client, test_user, db_session, monkeypatch):
    owner = test_user.id
    row = SleepRecord(user_id=owner, sleep_start=datetime(2025, 1, 2, 1),
                      sleep_end=datetime(2025, 1, 2, 8), duration_hours=7)
    db_session.add(row)
    db_session.commit()
    calls = []

    def lock(db, user_id):
        assert not db.deleted
        calls.append(user_id)
        lock_diary_owner(db, user_id)

    monkeypatch.setattr(sleep, "lock_diary_owner", lock, raising=False)
    response = client.delete(f"/sleep/{row.id}", headers=headers(test_user))
    assert response.status_code == 200
    assert calls == [owner]


def test_batch_sqlite_reports_overlap_between_rows_and_rolls_back(client, test_user, db_session):
    second = {**SLEEP, "sleep_start": "2025-01-03T01:30:00"}
    response = client.post("/import/batch", json={"sleeps": [SLEEP, second]}, headers=headers(test_user))
    assert response.status_code == 409
    assert db_session.query(SleepRecord).count() == 0
