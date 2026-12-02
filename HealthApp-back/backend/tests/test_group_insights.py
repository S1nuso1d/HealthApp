"""Тесты исправленной статистики инсайтов (без БД)."""

import random

from app.services.analytics.group_insights import build_group_insights
from app.services.analytics.stats import (
    benjamini_hochberg,
    compare_groups,
    normalize_bedtime_hour,
)


def _row(**kw):
    base = {
        "late_caffeine": False, "late_meal": False, "high_evening_activity": False,
        "meal_count": 2, "hydration_ml": 1800, "activity_minutes": 30,
        "sleep_duration": 7.0, "next_sleep_duration": 7.5, "next_sleep_start_hour": 23.5,
        "energy": 6.0,
    }
    base.update(kw)
    return base


def _types(rows):
    return {i["insight_type"] for i in build_group_insights(rows, 14)}


def test_late_caffeine_is_compared_with_next_night_sleep():
    rows = []
    for i in range(10):
        late = i % 2 == 0
        rows.append(_row(
            late_caffeine=late,
            next_sleep_duration=(5.4 + 0.05 * i) if late else (7.6 + 0.05 * i),
            sleep_duration=7.5 if late else 5.5,  # прошлая ночь «обманывает» в обратную сторону
        ))
    assert "late_caffeine_sleep_impact" in _types(rows)


def test_same_night_sleep_alone_does_not_create_evening_insight():
    rows = []
    for i in range(10):
        late = i % 2 == 0
        rows.append(_row(
            late_caffeine=late,
            sleep_duration=5.4 + 0.05 * i if late else 7.6 + 0.05 * i,
            next_sleep_duration=7.0 + 0.1 * (i % 3),  # следующая ночь одинаковая
        ))
    assert "late_caffeine_sleep_impact" not in _types(rows)


def test_missing_sleep_is_not_counted_as_zero_hours():
    rows = []
    for i in range(12):
        rows.append(_row(
            sleep_duration=None if i % 2 else 7.5,  # половина дней без записи сна
            energy=3.0 if i % 2 else 7.0 + 0.1 * (i % 3),  # и в эти дни энергия низкая
        ))
    assert "short_sleep_low_energy" not in _types(rows)


def test_tiny_groups_are_not_enough():
    rows = [_row(late_caffeine=i < 2, next_sleep_duration=5.0 if i < 2 else 8.0) for i in range(6)]
    assert "late_caffeine_sleep_impact" not in _types(rows)


def test_days_without_any_meal_log_are_not_days_without_caffeine():
    rows = []
    for i in range(12):
        late = i < 4
        rows.append(_row(
            late_caffeine=late,
            meal_count=2 if late or i >= 10 else 0,  # «без фактора» почти без записей о еде
            next_sleep_duration=5.5 + 0.05 * i if late else 8.0 + 0.05 * i,
        ))
    # в группе «без фактора» остаётся только 2 дня с записями → вывода быть не должно
    assert "late_caffeine_sleep_impact" not in _types(rows)


def test_noise_rarely_produces_insights():
    rng = random.Random(123)
    hits = 0
    runs = 300
    for _ in range(runs):
        rows = []
        for _ in range(28):
            rows.append(_row(
                late_caffeine=rng.random() < 0.4, late_meal=rng.random() < 0.35,
                high_evening_activity=rng.random() < 0.3,
                next_sleep_duration=rng.gauss(7.2, 1.0), next_sleep_start_hour=rng.gauss(23.5, 1.0),
                sleep_duration=rng.gauss(7.2, 1.0), energy=max(1, min(10, rng.gauss(6, 1.5))),
                hydration_ml=max(0, rng.gauss(1800, 500)), activity_minutes=max(0, rng.gauss(30, 25)),
            ))
        hits += bool(build_group_insights(rows, 28))
    # прежняя логика «разница средних выше порога» давала инсайт почти в 100% случаев
    assert hits / runs < 0.35


def test_bedtime_wraps_around_midnight():
    assert normalize_bedtime_hour(0.5) == 24.5
    assert normalize_bedtime_hour(23.5) == 23.5
    assert (normalize_bedtime_hour(23.5) + normalize_bedtime_hour(0.5)) / 2 == 24.0


def test_compare_groups_matches_welch_and_requires_min_size():
    assert compare_groups([1, 2], [3, 4, 5]) is None
    c = compare_groups([6.1, 5.8, 6.4, 6.0], [7.5, 7.9, 7.2, 8.0, 7.4])
    assert c is not None and c.p_value < 0.001 and c.diff < 0


def test_benjamini_hochberg_is_monotone_and_bounded():
    adj = benjamini_hochberg([0.01, 0.04, 0.03, 0.2])
    assert all(0 <= x <= 1 for x in adj)
    assert adj[0] <= adj[2] <= adj[1] + 1e-9 or adj[2] <= adj[1]
