import json

import pytest

from app.eval_dataset import generate_dataset
from app.tuning import (
    compare_with_default,
    evaluate_weights,
    load_dataset,
    summarize,
    tune_weights,
    weight_grid,
)


def small_dataset(seed: int = 1) -> dict:
    return generate_dataset(
        num_profiles=8, num_jobs=50, candidates_per_query=15, seed=seed)


def test_weight_grid_covers_simplex() -> None:
    grid = weight_grid(0.1)

    assert len(grid) == 66
    assert all(abs(alpha + beta + gamma - 1.0) < 1e-9 for alpha, beta, gamma in grid)
    assert (0.40, 0.40, 0.20) in grid


@pytest.mark.parametrize("step", [0.0, -0.1, 0.3, 2.0])
def test_weight_grid_rejects_invalid_step(step: float) -> None:
    with pytest.raises(ValueError):
        weight_grid(step)


def test_dataset_generation_is_deterministic() -> None:
    first = small_dataset(seed=7)
    second = small_dataset(seed=7)

    assert first == second
    assert first["seed"] == 7


def test_generated_dataset_shape_and_relevance() -> None:
    dataset = generate_dataset(
        num_profiles=6, num_jobs=40, candidates_per_query=12, seed=2)

    assert len(dataset["queries"]) == 6
    assert len(dataset["jobs"]) == 40
    for query in dataset["queries"]:
        judgments = query["judgments"]
        assert len(judgments) == 12
        assert sum(1 for item in judgments if item["relevance"] >= 1) >= 3
        assert all(0 <= item["relevance"] <= 3 for item in judgments)
        assert all(0.0 <= item["sim_semantic"] <= 1.0 for item in judgments)


def test_evaluate_weights_returns_metrics() -> None:
    metrics = evaluate_weights(small_dataset(), 0.4, 0.4, 0.2)

    assert metrics["queries"] == 8
    assert 0.0 <= metrics["ndcg_at_k"] <= 1.0
    assert 0.0 <= metrics["precision_at_k"] <= 1.0


def test_tune_weights_returns_valid_best_and_matches_or_beats_default() -> None:
    dataset = small_dataset(seed=3)

    results = tune_weights(dataset, step=0.1)
    best = results[0]
    baseline = evaluate_weights(dataset, 0.6, 0.4, 0.0)

    assert abs(best.alpha + best.beta + best.gamma - 1.0) < 1e-9
    assert best.ndcg_at_k >= baseline["ndcg_at_k"] - 1e-9
    assert all(best.ndcg_at_k >= item.ndcg_at_k - 1e-12 for item in results)


def test_compare_with_default_reports_gains() -> None:
    dataset = small_dataset(seed=4)
    best = tune_weights(dataset, step=0.2)[0]

    comparison = compare_with_default(dataset, best)

    assert comparison["baseline"]["alpha"] == 0.6
    assert comparison["best"]["alpha"] == best.alpha
    assert comparison["ndcg_gain"] >= -1e-9


def test_summarize_contains_table_header() -> None:
    dataset = small_dataset(seed=5)
    table = summarize(tune_weights(dataset, step=0.2), top_n=3)

    assert "NDCG@K" in table
    assert len(table.splitlines()) == 5


def test_load_dataset_roundtrip(tmp_path) -> None:
    path = tmp_path / "dataset.json"
    path.write_text(json.dumps(small_dataset()), encoding="utf-8")

    dataset = load_dataset(path)

    assert len(dataset["queries"]) == 8
    assert len(dataset["jobs"]) == 50


def test_load_dataset_rejects_empty(tmp_path) -> None:
    path = tmp_path / "empty.json"
    path.write_text(json.dumps({"jobs": [], "queries": []}), encoding="utf-8")

    with pytest.raises(ValueError):
        load_dataset(path)
