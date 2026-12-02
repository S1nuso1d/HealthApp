from datetime import date, timedelta

from app.services.analytics.weekly_story import build_weekly_story

TODAY = date(2026, 10, 29)


def _row(offset: int, **kw):
    d = TODAY - timedelta(days=offset)
    base = {"day": d.isoformat(), "sleep_duration": 7.5, "hydration_ml": 2000, "meal_count": 3, "steps": 6000, "energy": 6.0}
    base.update(kw)
    return base


def test_not_enough_data_gives_a_helpful_message():
    story = build_weekly_story([_row(0), _row(1)], [], TODAY)
    assert story["enough_data"] is False and story["lines"] == [] and story["message"]


def test_best_day_and_week_over_week_change():
    rows = [_row(i, sleep_duration=7.8, energy=5.0) for i in range(0, 7)]
    rows[3] = _row(3, sleep_duration=8.0, energy=9.0)  # лучший день
    rows += [_row(i, sleep_duration=6.8) for i in range(7, 14)]
    story = build_weekly_story(rows, [], TODAY)
    kinds = [l["kind"] for l in story["lines"]]
    assert "best_day" in kinds and "change" in kinds
    best = next(l for l in story["lines"] if l["kind"] == "best_day")["text"]
    assert "энергия 9 из 10" in best
    change = next(l for l in story["lines"] if l["kind"] == "change")["text"]
    assert "Сон стал длиннее" in change


def test_short_night_is_explained_by_the_evening_before_only():
    rows = [_row(i, sleep_duration=7.6) for i in range(0, 7)]
    rows[2] = _row(2, sleep_duration=5.2)
    rows[3] = _row(3, late_caffeine=True, late_meal=False)  # вечер перед короткой ночью (день раньше)
    story = build_weekly_story(rows, [], TODAY)
    sleep = next(l for l in story["lines"] if l["kind"] == "sleep")["text"]
    assert "поздний кофеин" in sleep and "поздний ужин" not in sleep


def test_no_invented_reason_when_evening_was_normal():
    rows = [_row(i, sleep_duration=7.6) for i in range(0, 7)]
    rows[2] = _row(2, sleep_duration=5.2)
    story = build_weekly_story(rows, [], TODAY)
    sleep = next(l for l in story["lines"] if l["kind"] == "sleep")["text"]
    assert "ничего необычного" in sleep


def test_pattern_and_suggestion_only_from_validated_factors():
    rows = [_row(i) for i in range(0, 7)]
    weak = [{"insight_type": "late_caffeine_sleep_impact", "title": "Поздний кофеин", "impact": "negative", "confidence": 0.3}]
    assert build_weekly_story(rows, weak, TODAY)["try_next"] is None
    good = [{"insight_type": "late_caffeine_sleep_impact", "title": "Поздний кофеин связан с ухудшением сна", "impact": "negative", "confidence": 0.8}]
    story = build_weekly_story(rows, good, TODAY)
    assert story["try_next"] and any(l["kind"] == "pattern" for l in story["lines"])


def test_weekly_story_endpoint_returns_a_story(client, auth_headers):
    resp = client.get("/analytics/weekly-story", headers=auth_headers)
    assert resp.status_code == 200, resp.text
    body = resp.json()
    assert body["enough_data"] is False and body["message"]  # у нового пользователя данных ещё нет


def test_week_over_week_change_needs_more_than_a_tiny_gap():
    # разброс дней большой, средние отличаются на 0.4 ч — это не «изменение»
    this = [_row(i, sleep_duration=v) for i, v in enumerate([6.0, 8.5, 7.0, 8.0, 6.5, 8.2, 7.4])]
    prev = [_row(i + 7, sleep_duration=v) for i, v in enumerate([6.8, 7.9, 6.5, 8.1, 7.0, 7.4, 6.9])]
    story = build_weekly_story(this + prev, [], TODAY)
    assert not any(l["kind"] == "change" and "Сон" in l["text"] for l in story["lines"])


def test_a_person_who_always_sleeps_short_gets_no_bad_night_alarm():
    rows = [_row(i, sleep_duration=5.8 + 0.1 * (i % 3)) for i in range(0, 14)]
    story = build_weekly_story(rows, [], TODAY)
    assert not any(l["kind"] == "sleep" for l in story["lines"])
