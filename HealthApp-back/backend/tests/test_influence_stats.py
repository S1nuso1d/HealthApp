from app.services.influence_factors_service import _comparison_from_evidence


def test_comparison_carries_stats_for_the_shown_pair():
    evidence = [
        {"metric": "avg_sleep_hours_with_late_caffeine", "value": 6.4, "unit": "hours", "note": "с кофеином"},
        {"metric": "avg_sleep_hours_without_late_caffeine", "value": 7.5, "unit": "hours", "note": "без"},
        {"metric": "sleep_duration_p_value", "value": 0.03, "unit": None, "note": None},
        {"metric": "sleep_duration_effect_size", "value": -1.1, "unit": None, "note": None},
        {"metric": "sleep_duration_diff_ci95_low", "value": -1.8, "unit": "hours", "note": None},
        {"metric": "sleep_duration_diff_ci95_high", "value": -0.4, "unit": "hours", "note": None},
        {"metric": "sleep_start_p_value", "value": 0.2, "unit": None, "note": None},
    ]
    c = _comparison_from_evidence(evidence)
    assert c["with_factor_value"] == 6.4 and c["without_factor_value"] == 7.5
    assert c["p_value"] == 0.03 and c["effect_size"] == -1.1
    assert c["ci_low"] == -1.8 and c["ci_high"] == -0.4


def test_comparison_without_stats_still_works():
    evidence = [
        {"metric": "avg_x_with_factor", "value": 1.0, "unit": "hours"},
        {"metric": "avg_x_without_factor", "value": 2.0, "unit": "hours"},
    ]
    c = _comparison_from_evidence(evidence)
    assert c is not None and "p_value" not in c
