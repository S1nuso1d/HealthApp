import pytest

from app.core.security import create_access_token

START = "2026-03-01T10:00:00"
END = "2026-03-01T10:30:00"


@pytest.mark.parametrize(("path", "payload", "edit"), [
    ("hydration", dict(amount_ml=200, record_time=START), dict(amount_ml=300)),
    ("activity", dict(activity_type="walk", start_time=START, end_time=END, duration_minutes=30),
     dict(steps=123)),
    ("sleep", dict(sleep_start=START, sleep_end=END), dict(quality_score=50)),
    ("meal", dict(meal_type="snack", name="test", meal_time=START), dict(name="changed")),
    ("states", dict(mood=5, record_time=START), dict(mood=8)),
])
def test_diary_revisions_and_replay(client, test_user, path, payload, edit):
    token = create_access_token({"sub": str(test_user.id)})
    auth = {"Authorization": f"Bearer {token}", "X-Expected-User-Id": str(test_user.id)}
    create = {**auth, "Idempotency-Key": "create-1234"}
    result = client.post(f"/{path}/", headers=create, json=payload)
    assert result.status_code == 200
    assert result.json()["revision"] == 1
    assert client.post(f"/{path}/", headers=create, json=payload).json() == result.json()
    url = f"/{path}/{result.json()['id']}"
    updated = {**payload, **edit}
    stale = {**auth, "If-Match": '"1"'}
    assert client.put(url, headers={**auth, "If-Match": "bad"}, json=updated).status_code == 422
    put = {**stale, "Idempotency-Key": "update-1234"}
    response = client.put(url, headers=put, json=updated)
    assert response.status_code == 200
    assert response.json()["revision"] == 2
    assert client.put(url, headers=put, json=updated).json() == response.json()
    assert client.put(url, headers=stale, json=payload).status_code == 412
    assert client.delete(url, headers=stale).status_code == 412
    current = client.get(url, headers=auth).json()
    assert current["revision"] == 2
    assert edit.items() <= current.items()
    delete = {**put, "If-Match": '"2"'}
    assert client.delete(url, headers=delete).status_code == 200
    assert client.delete(url, headers=delete).headers["Idempotent-Replay"] == "true"
    assert client.get(url, headers=auth).status_code == 404
