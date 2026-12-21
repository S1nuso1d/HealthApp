"""Regression tests for sleep interval validation."""

from datetime import datetime, timedelta

import pytest


BASE = datetime(2026, 5, 13, 23, 0)


def payload(start=0, end=8, quality=80):
    return {
        "sleep_start": (BASE + timedelta(hours=start)).isoformat(),
        "sleep_end": (BASE + timedelta(hours=end)).isoformat(),
        "quality_score": quality,
        "source": "manual",
    }


def create_sleep(client, headers, start=0, end=8):
    return client.post(
        "/sleep/",
        json=payload(start, end),
        headers=headers,
    )


@pytest.mark.parametrize(
    "start,end",
    [
        (0, 8),
        (1, 7),
        (-1, 2),
        (7, 10),
        (-1, 9),
    ],
)
def test_overlapping_sleep_is_rejected(
    client, auth_headers, start, end
):
    first = create_sleep(client, auth_headers)
    assert first.status_code == 200, first.text

    second = create_sleep(
        client, auth_headers, start, end
    )

    assert second.status_code == 409, second.text


@pytest.mark.parametrize(
    "start,end",
    [
        (-2, 0),
        (8, 10),
        (15, 16),
    ],
)
def test_non_overlapping_sleep_is_allowed(
    client, auth_headers, start, end
):
    first = create_sleep(client, auth_headers)
    assert first.status_code == 200, first.text

    second = create_sleep(
        client, auth_headers, start, end
    )

    assert second.status_code == 200, second.text


def test_update_same_sleep_interval(
    client, auth_headers
):
    created = create_sleep(client, auth_headers)
    assert created.status_code == 200, created.text

    record_id = created.json()["id"]

    response = client.put(
        f"/sleep/{record_id}",
        json=payload(0, 8, quality=95),
        headers=auth_headers,
    )

    assert response.status_code == 200, response.text
    assert response.json()["quality_score"] == 95


def test_update_cannot_overlap_another_record(
    client, auth_headers
):
    first = create_sleep(client, auth_headers)
    second = create_sleep(client, auth_headers, 10, 12)

    assert first.status_code == 200, first.text
    assert second.status_code == 200, second.text

    record_id = second.json()["id"]

    response = client.put(
        f"/sleep/{record_id}",
        json=payload(7, 12),
        headers=auth_headers,
    )

    assert response.status_code == 409, response.text

    unchanged = client.get(
        f"/sleep/{record_id}",
        headers=auth_headers,
    )

    assert unchanged.status_code == 200
    assert unchanged.json()["duration_hours"] == 2


def test_deleted_interval_can_be_recreated(
    client, auth_headers
):
    created = create_sleep(client, auth_headers)
    assert created.status_code == 200, created.text

    record_id = created.json()["id"]

    deleted = client.delete(
        f"/sleep/{record_id}",
        headers=auth_headers,
    )

    assert deleted.status_code == 200, deleted.text

    recreated = create_sleep(client, auth_headers)
    assert recreated.status_code == 200, recreated.text