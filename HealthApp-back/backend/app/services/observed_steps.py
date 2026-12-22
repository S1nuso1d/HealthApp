"""Measured Health Connect day totals. Missing observations are not zero."""

from datetime import date, datetime, time, timedelta, timezone

from sqlalchemy.orm import Session

from app.models.health_connect import HealthConnectRecord
from app.models.health_sample import HealthSample


def observed_steps_by_day(
    db: Session, user_id: int, first_day: date, last_day: date
) -> dict[date, int]:
    start = datetime.combine(first_day, time.min, tzinfo=timezone.utc)
    end = datetime.combine(last_day + timedelta(days=1), time.min, tzinfo=timezone.utc)
    rows = (
        db.query(HealthSample, HealthConnectRecord)
        .join(HealthConnectRecord, HealthSample.health_connect_id == HealthConnectRecord.id)
        .filter(
            HealthSample.user_id == user_id,
            HealthConnectRecord.user_id == user_id,
            HealthSample.source == "health_connect",
            HealthSample.metric == "steps_daily",
            HealthSample.value1.is_not(None),
            HealthConnectRecord.source_type == "health_connect",
            HealthConnectRecord.source_provider == "android",
            HealthConnectRecord.record_type == "StepsDaily",
            HealthConnectRecord.entity_type == "health_samples",
            HealthConnectRecord.deleted.is_(False),
            HealthSample.recorded_at >= start,
            HealthSample.recorded_at < end,
        )
        .all()
    )
    observed = {}
    for sample, link in rows:
        try:
            day = date.fromisoformat(link.external_id)
        except ValueError:
            continue
        if first_day <= day <= last_day and sample.text_value == link.external_id:
            observed[day] = int(sample.value1)
    return observed



def deleted_steps_days(
    db: Session, user_id: int, first_day: date, last_day: date
) -> set[date]:
    """A deleted aggregate must not fall back to stale, unlinked HC estimates."""
    rows = db.query(HealthConnectRecord.external_id).filter(
        HealthConnectRecord.user_id == user_id,
        HealthConnectRecord.source_type == "health_connect",
        HealthConnectRecord.source_provider == "android",
        HealthConnectRecord.record_type == "StepsDaily",
        HealthConnectRecord.entity_type == "health_samples",
        HealthConnectRecord.deleted.is_(True),
        HealthConnectRecord.external_id >= first_day.isoformat(),
        HealthConnectRecord.external_id <= last_day.isoformat(),
    ).all()
    result = set()
    for (external_id,) in rows:
        try:
            result.add(date.fromisoformat(external_id))
        except ValueError:
            continue
    return result


def nonlegacy_steps_records(records):
    # Old unlinked HC rows cannot be reliably distinguished from fabricated
    # aggregate walks. Preserve the rows, but never resurrect their deleted total.
    return [
        record for record in records
        if record.source != "health_connect" or record.health_connect_id is not None
    ]
