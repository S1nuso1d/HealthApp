"""Невозможные значения отсекаются на входе (но необычные — нет: границы намеренно широкие)."""

from datetime import datetime, timedelta

import pytest
from pydantic import ValidationError

from app.schemas.activity import ActivityCreate
from app.schemas.health_sample import HealthSampleCreate
from app.schemas.meal import MealCreate


def _activity(**kw):
    now = datetime(2026, 5, 14, 10, 0)
    base = {"activity_type": "run", "start_time": now, "end_time": now + timedelta(minutes=30), "duration_minutes": 30}
    base.update(kw)
    return ActivityCreate(**base)


def test_absurd_meal_values_are_rejected():
    with pytest.raises(ValidationError):
        MealCreate(meal_type="lunch", name="x", meal_time=datetime(2026, 5, 14, 12), calories=1e9)
    with pytest.raises(ValidationError):
        MealCreate(meal_type="lunch", name="x", meal_time=datetime(2026, 5, 14, 12), protein_g=-5)


def test_large_but_real_values_are_accepted():
    assert MealCreate(meal_type="lunch", name="x", meal_time=datetime(2026, 5, 14, 12), calories=6500, protein_g=300).calories == 6500
    assert _activity(duration_minutes=600, avg_heart_rate=190).avg_heart_rate == 190


def test_impossible_activity_values_are_rejected():
    with pytest.raises(ValidationError):
        _activity(duration_minutes=-10)
    with pytest.raises(ValidationError):
        _activity(avg_heart_rate=400)


def test_health_samples_reject_nan_and_inf():
    base = {"recorded_at": datetime(2026, 5, 14, 10, 0), "metric": "heart_rate_bpm"}
    with pytest.raises(ValidationError):
        HealthSampleCreate(**base, value1=float("nan"))
    with pytest.raises(ValidationError):
        HealthSampleCreate(**base, value1=float("inf"))
    assert HealthSampleCreate(**base, value1=72).value1 == 72
