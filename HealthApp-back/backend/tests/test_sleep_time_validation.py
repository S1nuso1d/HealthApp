from datetime import datetime, timedelta

import pytest
from pydantic import ValidationError

from app.schemas.sleep import SleepCreate


@pytest.mark.parametrize("start,end", [
    ("2026-05-13T23:00:00", "2026-05-14T07:00:00+03:00"),
    ("2026-05-13T23:00:00+03:00", "2026-05-14T07:00:00"),
])
def test_mixed_timezone_formats_rejected(start, end):
    with pytest.raises(ValidationError):
        SleepCreate(sleep_start=start, sleep_end=end)


def test_overnight_duration():
    record = SleepCreate(sleep_start="2026-05-13T23:00:00", sleep_end="2026-05-14T07:00:00")
    assert record.sleep_end - record.sleep_start == timedelta(hours=8)


def test_offset_duration():
    record = SleepCreate(sleep_start="2026-05-13T23:00:00+02:00", sleep_end="2026-05-14T07:00:00+03:00")
    assert record.sleep_end - record.sleep_start == timedelta(hours=7)


def test_future_sleep_import_rejected(client, auth_headers):
    start = datetime.now() + timedelta(days=2)
    response = client.post("/import/batch", headers=auth_headers, json={"sleeps": [{
        "sleep_start": start.isoformat(), "sleep_end": (start + timedelta(hours=8)).isoformat(),
    }]})
    assert response.status_code == 400, response.text
    assert client.get("/sleep/history", headers=auth_headers).json() == []
