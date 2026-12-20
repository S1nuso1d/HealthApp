from app.api.data_import import _apply_batch
from app.schemas.import_schema import ImportBatchRequest, ImportBatchResponse


def test_repeating_health_connect_batch_is_idempotent(db_session, test_user):
    payload = ImportBatchRequest.model_validate({
        "hydration": [
            {
                "amount_ml": 250,
                "record_time": "2026-06-01T08:00:00+00:00",
                "source": "health_connect",
            }
        ],
        "meals": [
            {
                "meal_type": "breakfast",
                "name": "Health Connect breakfast",
                "meal_time": "2026-06-01T08:15:00+00:00",
                "calories": 320,
                "source": "health_connect",
            }
        ],
        "sleeps": [
            {
                "sleep_start": "2026-05-31T23:00:00+00:00",
                "sleep_end": "2026-06-01T07:00:00+00:00",
                "source": "health_connect",
            }
        ],
        "activities": [
            {
                "activity_type": "walk",
                "start_time": "2026-06-01T09:00:00+00:00",
                "end_time": "2026-06-01T09:30:00+00:00",
                "duration_minutes": 30,
                "steps": 2500,
                "source": "health_connect",
            }
        ],
        "health_samples": [
            {
                "recorded_at": "2026-06-01T09:30:00+00:00",
                "metric": "heart_rate_bpm",
                "value1": 72,
                "source": "health_connect",
            }
        ],
    })

    first = ImportBatchResponse()
    second = ImportBatchResponse()
    _apply_batch(db_session, test_user, first, payload)
    db_session.commit()
    _apply_batch(db_session, test_user, second, payload)
    db_session.commit()

    assert first.model_dump() == {
        "hydration_created": 1,
        "meals_created": 1,
        "sleeps_created": 1,
        "activities_created": 1,
        "health_samples_created": 1,
        "errors": [],
    }
    assert second.model_dump() == {
        "hydration_created": 0,
        "meals_created": 0,
        "sleeps_created": 0,
        "activities_created": 0,
        "health_samples_created": 0,
        "errors": [],
    }
