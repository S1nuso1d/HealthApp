from datetime import datetime, timedelta, timezone

import pytest

from app.core.security import create_access_token
from app.models.analysis_run import AnalysisRun
from app.models.saved_recommendation import SavedRecommendation
from app.models.user import User
from app.services.analytics.analytics_compare_service import compare_analysis_runs


def test_compare_returns_new_persistent_and_resolved_saved_recommendations(client, db_session, test_user):
    base_time = datetime.now(timezone.utc) - timedelta(days=2)
    scores = {
        "health_score": 50, "sleep_score": 50, "hydration_score": 50,
        "activity_score": 50, "nutrition_score": 50, "state_score": 50,
    }
    previous = AnalysisRun(user_id=test_user.id, created_at=base_time, **scores)
    current = AnalysisRun(user_id=test_user.id, created_at=base_time + timedelta(days=1), **scores)
    foreign = User(email="compare-foreign@example.test", hashed_password="fixture-unused")
    db_session.add_all([previous, current, foreign])
    db_session.flush()

    def item(run, title, category="sleep", owner=test_user):
        return SavedRecommendation(
            user_id=owner.id, analysis_run_id=run.id, title=title,
            category=category, description="Synthetic recommendation",
        )

    db_session.add_all([
        item(previous, "Old recommendation"),
        item(previous, "common recommendation"),
        item(current, "Common Recommendation", "SLEEP"),
        item(current, "New recommendation", "activity"),
        item(current, "Foreign recommendation", owner=foreign),
    ])
    db_session.commit()
    headers = {"Authorization": f"Bearer {create_access_token({'sub': str(test_user.id)})}"}
    response = client.get("/analytics/compare", headers=headers)
    assert response.status_code == 200
    data = response.json()
    assert data["summary"]["previous_run_id"] == previous.id
    assert data["summary"]["current_run_id"] == current.id
    assert {row["title"]: (row["status"], row["previous_exists"], row["current_exists"])
            for row in data["recommendation_statuses"]} == {
        "Old recommendation": ("resolved", True, False),
        "Common Recommendation": ("persistent", True, True),
        "New recommendation": ("new", False, True),
    }

def _run(run_id, date, **overrides):
    scores = {
        "health_score": 50, "sleep_score": 50, "hydration_score": 50,
        "activity_score": 50, "nutrition_score": 50, "state_score": 50,
    }
    return AnalysisRun(id=run_id, created_at=date, **(scores | overrides))


@pytest.mark.parametrize("bad_score", [None, float("nan"), float("inf"), float("-inf")])
def test_preflight_refuses_missing_or_nonfinite_metrics(bad_score):
    same_time = datetime(2026, 1, 2, tzinfo=timezone.utc)
    pair = (_run(1, same_time), _run(2, same_time, activity_score=bad_score))
    with pytest.raises(ValueError) as err:
        compare_analysis_runs(*pair, [], [])
    assert err.value.reason == "incomplete_scores"


def test_identical_or_reversed_runs_rejected_and_tie_breaks_by_id():
    utc = datetime(2026, 1, 2, tzinfo=timezone.utc)
    same_instant = utc.astimezone(timezone(timedelta(hours=3)))
    first, second = _run(1, utc), _run(2, same_instant)
    result = compare_analysis_runs(first, second, [], [])
    assert result["summary"]["current_run_id"] == 2

    for previous, current in ((first, first), (second, first),
                              (_run(1, utc + timedelta(days=1)), _run(2, utc))):
        with pytest.raises(ValueError) as err:
            compare_analysis_runs(previous, current, [], [])
        assert err.value.reason == "invalid_order"


def test_compare_endpoint_rejects_bad_pairs_and_incomplete_data(client, db_session, test_user):
    stamp = datetime(2026, 1, 2, tzinfo=timezone.utc)
    first, second = _run(1, stamp), _run(2, stamp)
    incomplete = _run(3, stamp + timedelta(days=1), hydration_score=None)
    for run in (first, second, incomplete):
        run.user_id = test_user.id
    db_session.add_all([first, second, incomplete])
    db_session.commit()
    headers = {"Authorization": f"Bearer {create_access_token({'sub': str(test_user.id)})}"}

    def compare(**params):
        return client.get("/analytics/compare", params=params, headers=headers)

    for params in ({"previous_run_id": 1}, {"current_run_id": 2},
                   {"previous_run_id": 2, "current_run_id": 1},
                   {"previous_run_id": 2, "current_run_id": 2}):
        assert compare(**params).status_code == 422
    assert compare().status_code == 409
    assert compare(previous_run_id=1, current_run_id=3).status_code == 409
    valid = compare(previous_run_id=1, current_run_id=2)
    assert valid.status_code == 200
    assert valid.json()["summary"]["health_score_delta"] == 0
