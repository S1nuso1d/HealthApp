from datetime import datetime, timedelta, timezone

from app.core.security import create_access_token
from app.models.profile import UserProfile


def _auth(owner):
    return {"Authorization": f"Bearer {create_access_token({'sub': str(owner.id)})}"}


def test_hydration_update_future_rejection_and_delete(client, auth_headers, test_user):
    now = datetime.now().replace(microsecond=0)
    old = (now - timedelta(days=1)).isoformat()
    created = client.post("/hydration/", headers=auth_headers, json={
        "amount_ml": 250, "record_time": old, "source": "manual",
    })
    assert created.status_code == 200
    path = f"/hydration/{created.json()['id']}"
    other = _auth(test_user)
    assert client.get(path, headers=other).status_code == 404
    assert client.put(path, headers=other, json={"amount_ml": 300}).status_code == 404
    assert client.delete(path, headers=other).status_code == 404

    update = client.put(path, headers=auth_headers, json={"amount_ml": 350})
    assert update.status_code == 200
    assert update.json()["amount_ml"] == 350
    assert update.json()["record_time"] == old
    future = (now + timedelta(days=1)).isoformat()
    assert client.put(path, headers=auth_headers, json={
        "amount_ml": 1, "record_time": future,
    }).status_code == 400
    assert client.put(path, headers=auth_headers, json={"amount_ml": 0}).status_code == 422
    assert client.get(path, headers=auth_headers).json()["amount_ml"] == 350
    assert client.delete(path, headers=auth_headers).status_code == 200
    assert client.get(path, headers=auth_headers).status_code == 404


def test_imported_weight_does_not_replace_manual_profile_weight(client, auth_headers, test_user, db_session):
    db_session.add(UserProfile(user_id=test_user.id))
    db_session.commit()
    headers = _auth(test_user)
    assert client.put("/profile/me", headers=headers, json={"weight_kg": 76.5}).status_code == 200
    invalid = client.put("/profile/me", headers=headers, json={"weight_kg": 0})
    assert invalid.status_code == 422
    recorded = (datetime.now(timezone.utc) - timedelta(days=1)).isoformat()
    response = client.post("/import/health-connect/v1", headers=headers, json={
        "expected_user_id": test_user.id,
        "changes": [{
            "op": "upsert", "source_type": "health_connect", "source_provider": "android",
            "source_application": "example.scale", "record_type": "WeightRecord",
            "external_id": "qa-weight-sample", "modified_at": recorded,
            "entity_type": "health_samples",
            "data": {"source": "health_connect", "metric": "weight_kg",
                     "recorded_at": recorded, "value1": 74.25},
        }],
    })
    assert response.status_code == 200
    assert response.json()["errors"] == []
    sample_path = "/health/samples?days=7&metrics=weight_kg"
    samples = client.get(sample_path, headers=headers)
    assert samples.status_code == 200
    assert [(row["metric"], row["value1"], row["source"]) for row in samples.json()] == [
        ("weight_kg", 74.25, "health_connect"),
    ]
    assert client.get(sample_path, headers=auth_headers).json() == []
    assert client.get("/profile/me", headers=headers).json()["weight_kg"] == 76.5
