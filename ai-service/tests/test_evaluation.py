import pytest

from app.evaluation import dcg, evaluate_ranking, ndcg_at_k, precision_at_k


def test_dcg_uses_exponential_gain_and_log_discount() -> None:
    assert dcg([1, 0]) == pytest.approx(1.0)
    assert dcg([3]) == pytest.approx(7.0)


def test_ndcg_is_one_when_ranked_by_relevance() -> None:
    assert ndcg_at_k([3, 2, 1, 0], 10) == pytest.approx(1.0)


def test_ndcg_penalizes_reversed_order() -> None:
    assert ndcg_at_k([0, 1, 2, 3], 4) < ndcg_at_k([3, 2, 1, 0], 4)


def test_ndcg_respects_k() -> None:
    assert ndcg_at_k([0, 0, 3], 2) == pytest.approx(0.0)
    assert ndcg_at_k([3, 2, 1, 0], 2) == pytest.approx(1.0)


def test_ndcg_zero_when_no_relevant_item() -> None:
    assert ndcg_at_k([0, 0, 0], 10) == pytest.approx(0.0)


def test_precision_counts_relevant_items_over_k() -> None:
    assert precision_at_k([1, 0, 1, 0, 0], 5) == pytest.approx(0.4)
    assert precision_at_k([1, 1, 0, 0], 2) == pytest.approx(1.0)


def test_precision_supports_threshold_and_short_lists() -> None:
    assert precision_at_k([3, 2, 1, 0], 2, threshold=2) == pytest.approx(1.0)
    assert precision_at_k([1, 1], 4) == pytest.approx(0.5)


def test_evaluate_ranking_reports_both_metrics() -> None:
    metrics = evaluate_ranking([3, 2, 1, 0], 2)

    assert metrics == pytest.approx({"precision@2": 1.0, "ndcg@2": 1.0})


@pytest.mark.parametrize("k", [0, -1])
def test_metrics_reject_non_positive_k(k: int) -> None:
    with pytest.raises(ValueError):
        ndcg_at_k([1], k)
    with pytest.raises(ValueError):
        precision_at_k([1], k)
