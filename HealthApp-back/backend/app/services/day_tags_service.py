"""Пометки дней («болею», «в поездке», «стресс») и исключение таких дней из анализа."""

from __future__ import annotations

from datetime import date, timedelta
from typing import Iterable


# Пометки, которые «замораживают» серию дней подряд: болезнь и поездка не должны её обнулять.
FREEZE_TAGS = ("ill", "travel")


def streak_bridged(last_active: date, today: date, frozen: set[date]) -> bool:
    """True, если все пропущенные дни между последним днём активности и сегодня помечены."""
    gap = [last_active + timedelta(days=i) for i in range(1, (today - last_active).days)]
    return bool(gap) and all(day in frozen for day in gap)


def excluded_days(tagged: Iterable[date]) -> set[date]:
    """Дни, которые нужно убрать из статистики.

    Помеченный день исключается сам, а также предыдущий: ночь перед болезнью или
    поездкой уже могла быть нетипичной, и вечерние привычки того дня нельзя честно
    сравнивать со сном этой ночи.
    """
    result: set[date] = set()
    for day in tagged:
        result.add(day)
        result.add(day - timedelta(days=1))
    return result
