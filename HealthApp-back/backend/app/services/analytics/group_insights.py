"""Инсайты «дни с фактором» против «дней без» — исправленная версия.

Что изменилось относительно старого блока в CorrelationAnalyzer:
1. Вечерние факторы (поздний кофеин, ужин, тренировка) сравниваются со сном СЛЕДУЮЩЕЙ
   ночи (`next_sleep_*`). Раньше брался сон, закончившийся в то же утро, то есть
   предыдущая ночь — причина и следствие были перепутаны.
2. Дни без записи сна не считаются днями с нулём часов сна — они просто исключены.
3. Время засыпания усредняется с учётом полуночи.
4. Вывод показываем только если разница заметна на практике И статистически
   правдоподобна (критерий Уэлча, p ≤ 0.10), в каждой группе не меньше 3 дней.
5. В evidence добавлены p-value, размер эффекта и 95% ДИ — это связь, не доказательство.
"""

from __future__ import annotations

import json
from typing import Any, Callable

from app.services.analytics.stats import (
    EXPLORATORY_P,
    GroupComparison,
    benjamini_hochberg,
    compare_groups,
    confidence_from_comparison,
)

# Мы проверяем сразу ~9 гипотез; без поправки на множественные сравнения «хоть один ложный
# инсайт» случается заметно чаще, чем 5%. Показываем инсайт, только если p после поправки
# Бенджамини–Хохберга не больше FDR_Q.
# Симуляция (28 дней, 2000 наборов данных): без поправки ложный инсайт на «шуме» — ~20%, с FDR_Q=0.15 — ~9%;
# реальный эффект «поздний кофеин → сон» находится в 74% случаев вместо 84%, «короткий сон → энергия» — в 34% вместо 39%.
FDR_Q = 0.15


def _evidence(metric: str, value: float, unit: str | None, note: str | None) -> dict:
    return {"metric": metric, "value": round(float(value), 2), "unit": unit, "note": note}


def _stat_evidence(prefix: str, c: GroupComparison, unit: str | None) -> list[dict]:
    return [
        _evidence(f"{prefix}_p_value", c.p_value, None, "p-value критерия Уэлча (чем меньше, тем реже это случайность)"),
        _evidence(f"{prefix}_effect_size", c.hedges_g, None, "Размер эффекта (g Хеджеса)"),
        _evidence(f"{prefix}_diff_ci95_low", c.ci_low, unit, "Нижняя граница 95% интервала разницы"),
        _evidence(f"{prefix}_diff_ci95_high", c.ci_high, unit, "Верхняя граница 95% интервала разницы"),
    ]


def _vals(rows: list[dict], key: str) -> list[float]:
    return [float(r[key]) for r in rows if r.get(key) is not None]


def _sleep_after_evening_factor(
    day_rows: list[dict[str, Any]],
    period_days: int,
    *,
    factor_key: str,
    logged_key: str | None = None,
    insight_type: str,
    title: str,
    dur_threshold: float,
    start_threshold: float,
    with_label: str,
    without_label: str,
    metric_suffix: str,
    severity_fn: Callable[[float | None, float | None], str],
    tests: list[float],
) -> dict | None:
    with_rows = [r for r in day_rows if r.get(factor_key)]
    # День, в котором ничего не записано, — не «день без фактора», а день без данных
    without_rows = [
        r for r in day_rows
        if not r.get(factor_key) and (logged_key is None or (r.get(logged_key) or 0) > 0)
    ]

    dur = compare_groups(_vals(with_rows, "next_sleep_duration"), _vals(without_rows, "next_sleep_duration"))
    start = compare_groups(_vals(with_rows, "next_sleep_start_hour"), _vals(without_rows, "next_sleep_start_hour"))

    tests.extend(c.p_value for c in (dur, start) if c is not None)
    dur_ok = dur is not None and dur.diff <= -dur_threshold and dur.p_value <= EXPLORATORY_P
    start_ok = start is not None and start.diff >= start_threshold and start.p_value <= EXPLORATORY_P
    if not (dur_ok or start_ok):
        return None

    passed = [c for c, ok in ((dur, dur_ok), (start, start_ok)) if ok and c is not None]
    primary = min(passed, key=lambda c: c.p_value)

    parts: list[str] = []
    evidence: list[dict] = []
    if dur_ok and dur is not None:
        parts.append(f"сон следующей ночью был короче в среднем на {abs(dur.diff):.1f} ч")
        evidence += [
            _evidence(f"avg_sleep_hours_with_{metric_suffix}", dur.mean_a, "hours", f"Сон следующей ночью: {with_label}"),
            _evidence(f"avg_sleep_hours_without_{metric_suffix}", dur.mean_b, "hours", f"Сон следующей ночью: {without_label}"),
        ]
        evidence += _stat_evidence("sleep_duration", dur, "hours")
    if start_ok and start is not None:
        parts.append(f"засыпание сдвигалось позже примерно на {start.diff:.1f} ч")
        evidence += [
            _evidence(f"avg_sleep_start_with_{metric_suffix}", start.mean_a % 24, "hour_of_day", f"Время засыпания: {with_label}"),
            _evidence(f"avg_sleep_start_without_{metric_suffix}", start.mean_b % 24, "hour_of_day", f"Время засыпания: {without_label}"),
        ]
        evidence += _stat_evidence("sleep_start", start, "hours")

    return {
        "insight_type": insight_type,
        "category": "correlation",
        "title": title,
        "description": f"После дней, когда {with_label}, " + " и ".join(parts) + ". Это связь в ваших данных, а не доказанная причина.",
        "confidence": confidence_from_comparison(primary),
        "severity": severity_fn(dur.diff if dur_ok and dur else None, start.diff if start_ok and start else None),
        "impact": "negative",
        "sample_with": primary.n_a,
        "sample_without": primary.n_b,
        "evidence_json": json.dumps(evidence, ensure_ascii=False),
        "window_days": period_days,
        "_p": primary.p_value,
    }


def _energy_insight(
    day_rows: list[dict[str, Any]],
    period_days: int,
    *,
    better_rows: list[dict],
    worse_rows: list[dict],
    insight_type: str,
    title: str,
    description: Callable[[float], str],
    better_metric: str,
    worse_metric: str,
    better_note: str,
    worse_note: str,
    min_diff: float = 1.0,
    impact: str = "negative",
    severity_fn: Callable[[float], str] = lambda d: "medium",
    tests: list[float],
) -> dict | None:
    c = compare_groups(_vals(better_rows, "energy_known"), _vals(worse_rows, "energy_known"))
    if c is not None:
        tests.append(c.p_value)
    if c is None or c.diff < min_diff or c.p_value > EXPLORATORY_P:
        return None
    evidence = [
        _evidence(worse_metric, c.mean_b, "score_1_10", worse_note),
        _evidence(better_metric, c.mean_a, "score_1_10", better_note),
    ] + _stat_evidence("energy", c, "score_1_10")
    return {
        "insight_type": insight_type,
        "category": "correlation",
        "title": title,
        "description": description(c.diff),
        "confidence": confidence_from_comparison(c),
        "severity": severity_fn(c.diff),
        "impact": impact,
        "sample_with": c.n_b,
        "sample_without": c.n_a,
        "evidence_json": json.dumps(evidence, ensure_ascii=False),
        "window_days": period_days,
        "_p": c.p_value,
    }


def build_group_insights(day_rows: list[dict[str, Any]], period_days: int) -> list[dict[str, Any]]:
    """day_rows: по строке на день (см. CorrelationAnalyzer). Возвращает инсайты-словари."""
    if len(day_rows) < 4:
        return []

    rows = []
    for r in day_rows:
        r = dict(r)
        e = r.get("energy")
        r["energy_known"] = float(e) if e is not None and float(e) > 0 else None  # 0.0 = «не отмечено»
        rows.append(r)

    found: list[dict] = []
    tests: list[float] = []  # p-value каждого выполненного сравнения (для поправки BH)

    def add(item: dict | None) -> None:
        if item is not None:
            found.append(item)

    add(_sleep_after_evening_factor(
        rows, period_days,
        factor_key="late_caffeine", logged_key="meal_count", insight_type="late_caffeine_sleep_impact",
        title="Поздний кофеин связан с ухудшением сна",
        dur_threshold=0.5, start_threshold=0.75,
        with_label="кофеин был поздно", without_label="кофеин был раньше или не было",
        metric_suffix="late_caffeine",
        severity_fn=lambda d, s: "high" if (d is not None and d <= -1.0) or (s is not None and s >= 1.5) else "medium",
        tests=tests,
    ))
    add(_sleep_after_evening_factor(
        rows, period_days,
        factor_key="late_meal", logged_key="meal_count", insight_type="late_meal_sleep_impact",
        title="Поздний приём пищи может ухудшать сон",
        dur_threshold=0.4, start_threshold=0.5,
        with_label="был поздний приём пищи", without_label="поздней еды не было",
        metric_suffix="late_meal",
        severity_fn=lambda d, s: "medium",
        tests=tests,
    ))
    add(_sleep_after_evening_factor(
        rows, period_days,
        factor_key="high_evening_activity", insight_type="evening_high_activity_sleep_impact",
        title="Поздняя интенсивная активность может мешать сну",
        dur_threshold=0.4, start_threshold=0.5,
        with_label="была поздняя интенсивная активность", without_label="поздней интенсивной активности не было",
        metric_suffix="evening_high_activity",
        severity_fn=lambda d, s: "medium",
        tests=tests,
    ))

    # Те же сутки: вода/сон сегодня -> энергия сегодня (причина раньше следствия)
    low_h = [r for r in rows if r.get("hydration_ml", 0) < 1600]
    good_h = [r for r in rows if r.get("hydration_ml", 0) >= 1600]
    add(_energy_insight(
        rows, period_days, better_rows=good_h, worse_rows=low_h,
        insight_type="low_hydration_low_energy",
        title="Низкая гидратация связана с более низкой энергией",
        description=lambda d: f"В дни с гидратацией ниже 1600 мл уровень энергии был ниже примерно на {d:.1f} балла.",
        better_metric="avg_energy_good_hydration", worse_metric="avg_energy_low_hydration",
        better_note="Средняя энергия в дни с лучшей гидратацией",
        worse_note="Средняя энергия в дни с низкой гидратацией",
        tests=tests,
    ))

    with_sleep = [r for r in rows if (r.get("sleep_duration") or 0) > 0]  # нет записи ≠ 0 часов
    short = [r for r in with_sleep if r["sleep_duration"] < 6.5]
    normal = [r for r in with_sleep if r["sleep_duration"] >= 6.5]
    add(_energy_insight(
        rows, period_days, better_rows=normal, worse_rows=short,
        insight_type="short_sleep_low_energy",
        title="Короткий сон связан со снижением энергии",
        description=lambda d: f"В дни, когда сон был короче 6.5 часов, энергия была ниже примерно на {d:.1f} балла.",
        better_metric="avg_energy_normal_sleep", worse_metric="avg_energy_short_sleep",
        better_note="Средняя энергия в дни с более длинным сном",
        worse_note="Средняя энергия в дни с коротким сном",
        severity_fn=lambda d: "high" if d >= 2.0 else "medium",
        tests=tests,
    ))

    strong = [r for r in rows if r.get("hydration_ml", 0) >= 1800 and r.get("activity_minutes", 0) >= 30]
    weak = [r for r in rows if r.get("hydration_ml", 0) < 1800 and r.get("activity_minutes", 0) < 30]
    add(_energy_insight(
        rows, period_days, better_rows=strong, worse_rows=weak,
        insight_type="hydration_activity_energy_positive",
        title="Гидратация и активность связаны с более высокой энергией",
        description=lambda d: f"В дни с лучшей гидратацией и хотя бы умеренной активностью энергия была выше примерно на {d:.1f} балла.",
        better_metric="avg_energy_good_hydration_and_activity", worse_metric="avg_energy_low_hydration_and_low_activity",
        better_note="Средняя энергия в дни с хорошей гидратацией и активностью",
        worse_note="Средняя энергия в дни со слабой гидратацией и низкой активностью",
        impact="positive", severity_fn=lambda d: "low",
        tests=tests,
    ))
    # Поправка на множественные сравнения: p каждого показанного инсайта сверяем с BH-скорректированным
    adj_values = benjamini_hochberg(tests)
    adj_by_p: dict[float, float] = {}
    for p, a in zip(tests, adj_values):
        adj_by_p[p] = min(a, adj_by_p.get(p, 1.0))
    result = []
    for item in found:
        p = item.pop("_p", None)
        if p is not None and adj_by_p.get(p, 1.0) > FDR_Q:
            continue
        result.append(item)
    return result
