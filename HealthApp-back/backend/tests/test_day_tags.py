from datetime import date

from app.services.day_tags_service import excluded_days, streak_bridged


def test_tagged_day_and_the_night_before_are_excluded():
    out = excluded_days([date(2026, 10, 10)])
    assert out == {date(2026, 10, 10), date(2026, 10, 9)}


def test_several_days_and_empty_input():
    assert excluded_days([]) == set()
    out = excluded_days([date(2026, 3, 1), date(2026, 3, 2)])
    assert date(2026, 2, 28) in out and date(2026, 3, 2) in out and len(out) == 3


def test_streak_survives_only_when_every_missed_day_is_frozen():
    last, today = date(2026, 10, 10), date(2026, 10, 13)
    assert streak_bridged(last, today, {date(2026, 10, 11), date(2026, 10, 12)}) is True
    assert streak_bridged(last, today, {date(2026, 10, 11)}) is False  # 12-е не помечено
    assert streak_bridged(last, date(2026, 10, 11), set()) is False  # пропусков нет


def test_day_tag_api_roundtrip(client, auth_headers):
    put = client.put("/day-tags/2026-10-10", json={"tag": "ill"}, headers=auth_headers)
    assert put.status_code == 200, put.text
    assert put.json() == {"day": "2026-10-10", "tag": "ill"}
    assert client.put("/day-tags/2026-10-10", json={"tag": "travel"}, headers=auth_headers).json()["tag"] == "travel"
    assert client.put("/day-tags/2026-10-10", json={"tag": "party"}, headers=auth_headers).status_code == 422
    assert client.delete("/day-tags/2026-10-10", headers=auth_headers).status_code == 200
    assert client.get("/day-tags?days=365", headers=auth_headers).status_code == 200
