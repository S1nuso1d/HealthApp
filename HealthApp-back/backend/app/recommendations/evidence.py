import json
from math import isfinite

from app.models.insight import Insight
from app.schemas.recommendation_explanation import RecommendationEvidence, RecommendationExplanation


_RULES = {
    "low_sleep_duration": ("average_sleep_hours", "hours", "Средняя длительность сна"),
    "low_hydration": ("average_water_ml", "ml", "Средний объём воды по записям"),
    "high_caffeine_intake": ("average_caffeine_mg", "mg", "Среднее потребление кофеина"),
    "low_daily_activity": ("average_steps", "steps", "Среднее число шагов"),
    "low_subjective_state": ("average_state_score", "score_1_10", "Средняя оценка самочувствия"),
}


def explanation_from_insight(insight: Insight) -> RecommendationExplanation | None:
    rule = _RULES.get(insight.insight_type)
    days = insight.window_days
    if rule is None or type(days) is not int or not 1 <= days <= 30 or not insight.evidence_json:
        return None
    metric, unit, label = rule
    try:
        evidence = json.loads(insight.evidence_json)
    except (TypeError, ValueError):
        return None
    if not isinstance(evidence, list):
        return None
    for raw in evidence:
        if not isinstance(raw, dict) or raw.get("metric") != metric or raw.get("unit") != unit:
            continue
        value = raw.get("value")
        if type(value) not in (int, float):
            continue
        try:
            number = float(value)
        except OverflowError:
            continue
        if not isfinite(number) or number < 0:
            continue
        if unit == "hours" and number > 24 or unit == "score_1_10" and not 1 <= number <= 10:
            continue
        return RecommendationExplanation(
            window_days=days,
            evidence=[RecommendationEvidence(metric=metric, label=label, value=number, unit=unit)],
        )
    return None
