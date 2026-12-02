"""Статистика для инсайтов: сравнение групп дней.

Модуль намеренно не зависит от БД и FastAPI — его можно тестировать отдельно.

Что исправляет по сравнению с прежней логикой («разница средних выше порога»):
- на 14 днях и группах по 2 дня случайный шум часто выглядел как «закономерность»;
  теперь нужен критерий Уэлча (p-value) и минимум дней в каждой группе;
- уверенность считается из p-value, размера выборки и размера эффекта, а не из
  фиксированной «базы» 0.55–0.65;
- время отхода ко сну — круговая величина (23:30 и 00:30 — это час разницы,
  а не 23): `normalize_bedtime_hour` переносит ночные часы через полночь.
"""

from __future__ import annotations

import math
from dataclasses import dataclass
from typing import Iterable

from scipy import stats as sp_stats

MIN_GROUP_SIZE = 3  # дней с данными в каждой группе
# Порог p для показа инсайта. Подобран симуляцией (см. tests/test_group_insights.py):
# при 0.05 и окне ≥28 дней ложный инсайт на «шумовых» данных появляется ~19% раз
# против ~97% у прежней логики «разница средних выше порога», а реальный эффект
# «поздний кофеин → сон» находится в ~83% случаев.
EXPLORATORY_P = 0.05
MIN_ANALYSIS_DAYS = 28  # окно для статистики; на 7 днях групп для сравнения почти нет


@dataclass(frozen=True)
class GroupComparison:
    n_a: int
    n_b: int
    mean_a: float
    mean_b: float
    diff: float  # mean_a - mean_b
    p_value: float
    hedges_g: float
    ci_low: float  # 95% ДИ разницы средних
    ci_high: float


def clean(values: Iterable[float | int | None]) -> list[float]:
    """Отбрасывает пропуски. Отсутствие записи — это не ноль."""
    return [float(v) for v in values if v is not None]


def _var(xs: list[float], mean: float) -> float:
    return sum((x - mean) ** 2 for x in xs) / (len(xs) - 1)


def compare_groups(
    a: Iterable[float | int | None],
    b: Iterable[float | int | None],
    min_n: int = MIN_GROUP_SIZE,
) -> GroupComparison | None:
    """Сравнение двух групп (критерий Уэлча). None, если данных мало."""
    xa, xb = clean(a), clean(b)
    na, nb = len(xa), len(xb)
    if na < min_n or nb < min_n or na < 2 or nb < 2:
        return None

    ma, mb = sum(xa) / na, sum(xb) / nb
    va, vb = _var(xa, ma), _var(xb, mb)
    diff = ma - mb
    se2 = va / na + vb / nb

    if se2 <= 0:
        # Нет разброса ни в одной группе. Если средние разные — точный
        # перестановочный p (полное разделение групп), иначе различий нет.
        p = 1.0 if diff == 0 else min(1.0, 2.0 / math.comb(na + nb, na))
        ci_low = ci_high = diff
    else:
        t = diff / math.sqrt(se2)
        denom = (va / na) ** 2 / (na - 1) + (vb / nb) ** 2 / (nb - 1)
        df = (se2 ** 2) / denom
        p = float(2 * sp_stats.t.sf(abs(t), df))
        margin = float(sp_stats.t.ppf(0.975, df)) * math.sqrt(se2)
        ci_low, ci_high = diff - margin, diff + margin

    pooled_var = ((na - 1) * va + (nb - 1) * vb) / (na + nb - 2)
    if pooled_var <= 0:
        g = 0.0 if diff == 0 else math.copysign(5.0, diff)
    else:
        g = diff / math.sqrt(pooled_var) * (1 - 3 / (4 * (na + nb) - 9))

    return GroupComparison(
        n_a=na,
        n_b=nb,
        mean_a=ma,
        mean_b=mb,
        diff=diff,
        p_value=min(1.0, max(0.0, p)),
        hedges_g=g,
        ci_low=ci_low,
        ci_high=ci_high,
    )


def confidence_from_comparison(c: GroupComparison, base: float = 0.30) -> float:
    """Уверенность 0.3–0.9: значимость, число дней в меньшей группе, размер эффекта."""
    significance = 1.0 - min(c.p_value / 0.20, 1.0)
    sample = min(min(c.n_a, c.n_b) / 7.0, 1.0)
    effect = min(abs(c.hedges_g) / 1.0, 1.0)
    return round(max(0.0, min(0.9, base + 0.35 * significance + 0.15 * sample + 0.15 * effect)), 2)


def normalize_bedtime_hour(hour: float | None) -> float | None:
    """Время отхода ко сну в «ночных» часах: 23:30 → 23.5, 00:30 → 24.5, 02:00 → 26.0.

    Дневные часы (≥ 12) не трогаем. Без этого среднее между 23:30 и 00:30 равно 12:00.
    """
    if hour is None:
        return None
    return hour + 24.0 if hour < 12.0 else hour


def benjamini_hochberg(p_values: list[float]) -> list[float]:
    """Поправка на множественные сравнения (FDR). Порядок результата = порядку входа."""
    m = len(p_values)
    if m == 0:
        return []
    order = sorted(range(m), key=lambda i: p_values[i])
    adjusted = [0.0] * m
    running_min = 1.0
    for rank in range(m, 0, -1):
        idx = order[rank - 1]
        running_min = min(running_min, p_values[idx] * m / rank)
        adjusted[idx] = running_min
    return adjusted
