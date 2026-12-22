import pytest

from app.services.achievement_service import TIER_DEFS, resolve_tier


RANKS = [
    ("bronze", "Бронза", 0),
    ("bronze_ii", "Бронза II", 60),
    ("silver", "Серебро", 120),
    ("gold", "Золото", 280),
    ("platinum", "Платина", 500),
    ("sapphire", "Сапфир", 680),
    ("diamond", "Алмаз", 850),
]


def test_api_rank_catalogue_has_exactly_the_seven_approved_ranks():
    assert [(rank["code"], rank["title"], rank["min_points"]) for rank in TIER_DEFS] == RANKS


@pytest.mark.parametrize("index", range(len(RANKS)))
def test_rank_changes_at_threshold_and_reports_next_rank(index):
    code, title, threshold = RANKS[index]
    rank = resolve_tier(threshold)
    assert (rank["code"], rank["title"], rank["min_points"]) == (code, title, threshold)
    if index:
        previous = resolve_tier(threshold - 1)
        assert (previous["code"], previous["next_code"], previous["points_to_next"]) == (RANKS[index - 1][0], code, 1)


@pytest.mark.parametrize("points", [850, 1050, 1300, 1550, 100000])
def test_historical_high_scores_remain_at_diamond(points):
    rank = resolve_tier(points)
    assert rank["code"] == "diamond"
    assert rank["next_code"] is rank["next_title"] is rank["points_to_next"] is None
