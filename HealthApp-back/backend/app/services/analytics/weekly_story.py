"""«Итоги недели» из собственных данных пользователя — без нейросети и без выдумок.

Каждая строка опирается на конкретные дни и числа; закономерность берётся только из
проверенных инсайтов (прошедших статистический критерий). Модуль без зависимостей от БД.
"""

from __future__ import annotations

from datetime import date, timedelta
from typing import Any

from app.services.analytics.stats import EXPLORATORY_P, compare_groups

_WEEKDAYS = ["понедельник", "вторник", "среду", "четверг", "пятницу", "субботу", "воскресенье"]
_WEEKDAYS_NOM = ["Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье"]

# Что попробовать по типу закономерности (формулировки — предложения, не диагнозы)
_TRY_NEXT = {
    "late_caffeine_sleep_impact": "Попробуйте две недели не пить кофе и крепкий чай после 16:00 — и посмотрите, изменится ли время засыпания.",
    "late_meal_sleep_impact": "Попробуйте ужинать хотя бы за 3 часа до сна на этой неделе.",
    "evening_high_activity_sleep_impact": "Попробуйте переносить интенсивные тренировки не позже чем за 3 часа до сна.",
    "short_sleep_low_energy": "Попробуйте ложиться на 30 минут раньше три вечера подряд и отметьте энергию утром.",
    "low_hydration_low_energy": "Попробуйте выпивать первый стакан воды сразу после пробуждения и вторую порцию до обеда.",
}


def _day(row: dict) -> date | None:
    try:
        return date.fromisoformat(str(row.get("day")))
    except ValueError:
        return None


def _has_data(row: dict) -> bool:
    return bool(
        (row.get("sleep_duration") or 0) > 0
        or (row.get("hydration_ml") or 0) > 0
        or (row.get("meal_count") or 0) > 0
        or (row.get("steps") or 0) > 0
    )


def _avg(values: list[float]) -> float | None:
    return sum(values) / len(values) if values else None


def _hm(hours: float) -> str:
    minutes = round(hours * 60)
    return f"{minutes // 60} ч {minutes % 60:02d} мин"


def _week_rows(rows: list[dict], start: date, end: date) -> list[dict]:
    return [r for r in rows if (d := _day(r)) is not None and start <= d <= end and _has_data(r)]


def _best_day(week: list[dict]) -> dict | None:
    scored = [r for r in week if (r.get("energy") or 0) > 0]
    if scored:
        return max(scored, key=lambda r: (r["energy"], r.get("sleep_duration") or 0))
    slept = [r for r in week if (r.get("sleep_duration") or 0) > 0]
    return max(slept, key=lambda r: min(r["sleep_duration"], 8.0)) if slept else None


def _change_lines(this_week: list[dict], prev_week: list[dict]) -> list[str]:
    lines: list[tuple[float, str]] = []
    specs = (
        ("sleep_duration", "Сон", 0.3, lambda d: f"{round(abs(d) * 60)} мин", "стал длиннее", "стал короче", True),
        ("hydration_ml", "Вода", 250.0, lambda d: f"{round(abs(d))} мл", "стала больше", "стала меньше", True),
        ("steps", "Шаги", 1000.0, lambda d: f"{round(abs(d)):,}".replace(",", " "), "стали чаще", "стали реже", True),
    )
    for key, label, threshold, fmt, up, down, _ in specs:
        a = [float(r[key]) for r in this_week if (r.get(key) or 0) > 0]
        b = [float(r[key]) for r in prev_week if (r.get(key) or 0) > 0]
        # Изменение показываем, только если оно заметно И отличимо от обычного разброса дней
        cmp = compare_groups(a, b)
        if cmp is None or abs(cmp.diff) < threshold or cmp.p_value > EXPLORATORY_P:
            continue
        diff = cmp.diff
        lines.append((abs(diff) / threshold, f"{label} {up if diff > 0 else down} в среднем на {fmt(diff)} по сравнению с прошлой неделей."))
    lines.sort(key=lambda x: -x[0])
    return [text for _, text in lines[:2]]


def _median(values: list[float]) -> float:
    s = sorted(values)
    mid = len(s) // 2
    return s[mid] if len(s) % 2 else (s[mid - 1] + s[mid]) / 2


def _short_night_line(week: list[dict], all_rows: list[dict]) -> str | None:
    nights = [r for r in week if (r.get("sleep_duration") or 0) > 0]
    if len(nights) < 3:
        return None
    worst = min(nights, key=lambda r: r["sleep_duration"])
    # «Обычная» ночь — по своей же истории пользователя (до 28 дней), устойчивая к выбросам:
    # медиана и MAD, а не среднее. Плохой считается ночь заметно ниже ЕГО обычного разброса.
    history = [float(r["sleep_duration"]) for r in all_rows if (r.get("sleep_duration") or 0) > 0]
    typical = _median(history) if len(history) >= 5 else _median([r["sleep_duration"] for r in nights])
    spread = 1.4826 * _median([abs(v - typical) for v in (history if len(history) >= 5 else [r["sleep_duration"] for r in nights])])
    if worst["sleep_duration"] > typical - max(0.75, 1.5 * spread):
        return None  # в пределах обычного для этого человека — «плохой ночи» нет
    d = _day(worst)
    prev = next((r for r in all_rows if _day(r) == (d - timedelta(days=1)) if d), None) if d else None
    reasons = []
    if prev:
        if prev.get("late_caffeine"):
            reasons.append("поздний кофеин")
        if prev.get("late_meal"):
            reasons.append("поздний ужин")
        if prev.get("high_evening_activity"):
            reasons.append("интенсивная вечерняя тренировка")
    night_for = _WEEKDAYS[d.weekday()] if d else "один из дней"
    base = f"Самая короткая ночь недели — на {night_for}: {_hm(worst['sleep_duration'])} (обычно {_hm(typical)})."
    if reasons:
        return base + " Накануне вечером: " + ", ".join(reasons) + "."
    return base + " В записях накануне вечером ничего необычного не отмечено."


def build_weekly_story(
    day_rows: list[dict[str, Any]],
    factors: list[dict[str, Any]],
    today: date,
) -> dict[str, Any]:
    this_week = _week_rows(day_rows, today - timedelta(days=6), today)
    prev_week = _week_rows(day_rows, today - timedelta(days=13), today - timedelta(days=7))

    if len(this_week) < 3:
        return {
            "enough_data": False,
            "days_used": len(this_week),
            "headline": "Пока мало данных для итогов недели",
            "lines": [],
            "try_next": None,
            "message": "Отмечайте сон, воду или еду хотя бы в 3 дня — и здесь появятся итоги.",
        }

    lines: list[dict[str, str]] = []
    best = _best_day(this_week)
    if best is not None and (d := _day(best)) is not None:
        parts = []
        if (best.get("sleep_duration") or 0) > 0:
            parts.append(f"сон {_hm(best['sleep_duration'])}")
        if (best.get("energy") or 0) > 0:
            parts.append(f"энергия {round(best['energy'])} из 10")
        lines.append({"kind": "best_day", "text": f"Лучший день недели — {_WEEKDAYS_NOM[d.weekday()].lower()}" + (": " + ", ".join(parts) if parts else ".")})

    for text in _change_lines(this_week, prev_week):
        lines.append({"kind": "change", "text": text})

    short = _short_night_line(this_week, day_rows)
    if short:
        lines.append({"kind": "sleep", "text": short})

    validated = [f for f in factors if f.get("impact") == "negative" and f.get("confidence", 0) >= 0.5]
    validated.sort(key=lambda f: -float(f.get("confidence") or 0))
    try_next = None
    if validated:
        top = validated[0]
        lines.append({"kind": "pattern", "text": f"Закономерность в ваших данных: {top.get('title')}."})
        try_next = _TRY_NEXT.get(str(top.get("insight_type")))

    return {
        "enough_data": True,
        "days_used": len(this_week),
        "headline": f"Итоги недели: {len(this_week)} из 7 дней с записями",
        "lines": lines,
        "try_next": try_next,
        "message": None,
    }
