from datetime import datetime, timedelta, timezone

import pytest

from app.core.security import create_access_token


def _workout(source="manual"):
    end = datetime.now().replace(microsecond=0) - timedelta(minutes=2)
    start = end - timedelta(minutes=25)
    return {
        "activity_type": "run",
        "start_time": start.isoformat(),
        "end_time": end.isoformat(),
        "duration_minutes": 25,
        "distance_km": 4.2,
        "calories_burned": 250.0,
        "source": source,
        "avg_speed_m_s": 2.8,
    }


@pytest.mark.parametrize("source", ["manual", "gps"])
def test_workout_android_contract_round_trip(client, auth_headers, test_user, source):
    payload = _workout(source)
    created = client.post("/activity/", headers=auth_headers, json=payload)
    assert created.status_code == 200
    workout = created.json()
    workout_id = workout["id"]
    assert {key: workout[key] for key in payload} == payload

    detail = client.get(f"/activity/{workout_id}", headers=auth_headers)
    assert detail.status_code == 200 and detail.json()["id"] == workout_id
    history = client.get("/activity/history", params={"limit": 1, "offset": 0}, headers=auth_headers)
    assert history.status_code == 200
    assert [row["id"] for row in history.json()] == [workout_id]

    other_token = create_access_token({"sub": str(test_user.id)})
    other = {"Authorization": f"Bearer {other_token}"}
    assert client.get(f"/activity/{workout_id}", headers=other).status_code == 404
    assert client.get("/activity/history", headers=other).json() == []
    assert client.get("/activity/today", headers=other).json() is None

    updated = client.put(f"/activity/{workout_id}", headers=auth_headers, json=dict(payload, notes="test note"))
    assert updated.status_code == 200 and updated.json()["notes"] == "test note"
    assert client.delete(f"/activity/{workout_id}", headers=auth_headers).status_code == 200
    assert client.get(f"/activity/{workout_id}", headers=auth_headers).status_code == 404


@pytest.mark.parametrize("invalid", ["reversed", "mixed_zone"])
def test_workout_invalid_interval_cannot_create_or_replace_record(client, auth_headers, invalid):
    payload = _workout()
    if invalid == "reversed":
        bad = dict(payload, start_time=payload["end_time"], end_time=payload["start_time"])
    else:
        end_utc = datetime.now(timezone.utc) - timedelta(minutes=2)
        bad = dict(payload, end_time=end_utc.isoformat())
    assert client.post("/activity/", headers=auth_headers, json=bad).status_code == 422
    created = client.post("/activity/", headers=auth_headers, json=payload)
    assert created.status_code == 200
    workout_id = created.json()["id"]
    assert client.put(f"/activity/{workout_id}", headers=auth_headers, json=bad).status_code == 422
    detail = client.get(f"/activity/{workout_id}", headers=auth_headers)
    assert detail.json()["end_time"] == payload["end_time"]
