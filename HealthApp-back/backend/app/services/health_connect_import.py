import re
from datetime import date, datetime, time, timedelta, timezone

from fastapi import HTTPException
from sqlalchemy.exc import DataError, IntegrityError
from sqlalchemy.orm import Session
from sqlalchemy.orm.exc import StaleDataError

from app.db.diary_lock import lock_diary_owner
from app.models.activity import ActivityRecord
from app.models.health_connect import HealthConnectRecord
from app.models.health_sample import HealthSample
from app.models.meal import MealRecord
from app.models.sleep import SleepRecord
from app.schemas.activity import ActivityCreate
from app.schemas.health_sample import HealthSampleCreate
from app.schemas.import_schema import HealthConnectBatchResponse, HealthConnectChange
from app.schemas.meal import MealCreate
from app.schemas.sleep import SleepCreate
from app.services.date_validation import ensure_datetime_not_future

ENTITIES = {
    "activities": (ActivityRecord, ActivityCreate),
    "sleeps": (SleepRecord, SleepCreate),
    "health_samples": (HealthSample, HealthSampleCreate),
    "meals": (MealRecord, MealCreate),
}


SAMPLE_METRICS = {
    "StepsDaily": "steps_daily",
    "HeartRateRecord": "heart_rate_bpm",
    "RestingHeartRateRecord": "resting_heart_rate_bpm",
    "HeartRateVariabilityRmssdRecord": "heart_rate_variability_ms",
    "BodyTemperatureRecord": "body_temperature_celsius",
    "HydrationRecord": "hydration_liters",
    "BloodPressureRecord": "blood_pressure_mmhg",
    "OxygenSaturationRecord": "spo2_percent",
    "BloodGlucoseRecord": "blood_glucose_mmol_l",
    "WeightRecord": "weight_kg",
    "HeightRecord": "height_cm",
    "BodyFatRecord": "body_fat_percent",
    "BasalMetabolicRateRecord": "bmr_kcal",
    "Vo2MaxRecord": "vo2_max",
    "PowerRecord": "power_w",
    "SpeedRecord": "speed_m_s",
    "DistanceRecord": "distance_m",
    "ActiveCaloriesBurnedRecord": "active_calories_kcal",
    "TotalCaloriesBurnedRecord": "total_calories_kcal",
}
RECORD_ENTITIES = {
    "ExerciseSessionRecord": "activities",
    "SleepSessionRecord": "sleeps",
    "NutritionRecord": "meals",
    **dict.fromkeys(SAMPLE_METRICS, "health_samples"),
}


def sleep_values(data: SleepCreate) -> dict:
    ensure_datetime_not_future(data.sleep_start)
    ensure_datetime_not_future(data.sleep_end)
    hours = round((data.sleep_end - data.sleep_start).total_seconds() / 3600, 2)
    if hours <= 0:
        raise ValueError("sleep_end must be after sleep_start")
    efficiency = None
    if data.time_in_bed_minutes and data.awake_time_minutes is not None:
        asleep = data.time_in_bed_minutes - data.awake_time_minutes
        efficiency = round((asleep / data.time_in_bed_minutes) * 100, 2)
    return dict(data.model_dump(), duration_hours=hours, sleep_efficiency=efficiency,
                source=data.source or "import")


def _utc_instant(value: str) -> str:
    match = re.fullmatch(
        r"(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})(?:\.(\d{1,9}))?(Z|[+-]\d{2}:[0-5]\d)",
        value,
    )
    if not match:
        raise ValueError
    whole, fraction, zone = match.groups()
    utc = datetime.fromisoformat(whole + zone).astimezone(timezone.utc)
    return f"{utc.isoformat()[:19]}.{(fraction or '').ljust(9, '0')}Z"


def _values(item: HealthConnectChange) -> dict | None:
    if RECORD_ENTITIES.get(item.record_type) != item.entity_type:
        raise ValueError
    daily = item.record_type == "StepsDaily"
    day = date.fromisoformat(item.external_id) if daily else None
    # The identifier is a device-local day, which may be one day ahead of UTC.
    latest_local_day = datetime.now(timezone.utc).date() + timedelta(days=1)
    if day is not None and (day.isoformat() != item.external_id or day > latest_local_day):
        raise ValueError
    if item.op == "delete":
        if item.data is not None:
            raise ValueError
        return None
    if not item.data or item.data.get("source") != "health_connect":
        raise ValueError
    _, schema = ENTITIES[item.entity_type]
    data = schema.model_validate(item.data, extra="forbid")
    if isinstance(data, SleepCreate):
        return sleep_values(data)
    values = data.model_dump()
    if isinstance(data, HealthSampleCreate) and data.metric != SAMPLE_METRICS[item.record_type]:
        raise ValueError
    if day is not None:
        canonical = datetime.combine(day, time.min, tzinfo=timezone.utc)
        raw_count = item.data.get("value1")
        if (
            data.recorded_at != canonical
            or type(raw_count) is not int
            or not 0 <= raw_count <= 200_000
            or data.period_end not in (None, canonical + timedelta(days=1))
            or data.value2 is not None
            or data.text_value not in (None, item.external_id)
        ):
            raise ValueError
        values["recorded_at"] = canonical
        values["text_value"] = item.external_id
    return values


def _apply_one(db: Session, owner: int, item: HealthConnectChange) -> tuple[bool, bool]:
    """Return whether a diary row changed and whether it was created."""
    instant = _utc_instant(item.modified_at)
    values = _values(item)
    key = dict(user_id=owner, source_type=item.source_type, source_provider=item.source_provider,
               record_type=item.record_type, external_id=item.external_id)
    link = db.query(HealthConnectRecord).filter_by(**key).one_or_none()
    if link is None:
        link = HealthConnectRecord(**key, entity_type=item.entity_type)
        db.add(link)
    elif link.entity_type != item.entity_type:
        raise ValueError
    elif instant < link.modified_at or (
        instant == link.modified_at and (link.deleted or item.op == "upsert")
    ):
        return False, False

    link.modified_at = instant
    link.deleted = item.op == "delete"
    link.source_application = item.source_application if not link.deleted else None
    db.flush()
    model, _ = ENTITIES[item.entity_type]
    row = db.query(model).filter_by(user_id=owner, health_connect_id=link.id).one_or_none()
    if row is not None and row.source != "health_connect":
        raise ValueError
    if values is not None and model is SleepRecord:
        overlapping = db.query(SleepRecord.id).filter(
            SleepRecord.user_id == owner,
            SleepRecord.sleep_start < values["sleep_end"],
            SleepRecord.sleep_end > values["sleep_start"],
        )
        if row is not None:
            overlapping = overlapping.filter(SleepRecord.id != row.id)
        if overlapping.first() is not None:
            raise ValueError
    if values is None:
        if row is not None:
            db.delete(row)
        return row is not None, False
    if row is None:
        db.add(model(user_id=owner, health_connect_id=link.id, **values))
        return True, True
    for field, value in values.items():
        setattr(row, field, value)
    return True, False


def apply_changes(db: Session, owner: int, changes: list[HealthConnectChange], result: HealthConnectBatchResponse) -> tuple[bool, set[date]]:
    lock_diary_owner(db, owner)
    changed = False
    days = set()
    for index, raw in enumerate(changes):
        try:
            item = HealthConnectChange.model_validate(raw)
            with db.begin_nested():
                mutated, created = _apply_one(db, owner, item)
        except (ValueError, TypeError, OverflowError, IntegrityError, DataError, StaleDataError, HTTPException):
            result.errors.append(f"changes[{index}]: изменение не применено")
            continue
        result.applied += 1
        changed |= mutated
        if created:
            counter = f"{item.entity_type}_created"
            setattr(result, counter, getattr(result, counter) + 1)
        if item.record_type == "StepsDaily":
            days.add(date.fromisoformat(item.external_id))
    return changed, days
