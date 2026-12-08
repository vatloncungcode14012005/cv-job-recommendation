"""Tinh chỉnh trọng số α, β, γ cho Recommendation Engine (M46).

Bộ dữ liệu thử (JSON) gồm danh sách tin dùng chung, danh sách truy vấn hồ sơ ứng viên
và nhãn liên quan 0–3 cho từng cặp hồ sơ–tin. Mỗi tổ hợp (α, β, γ) trên đơn hình
α + β + γ = 1 được chấm bằng công thức lai trong :mod:`app.recommendations`, sắp hạng
rồi đo ``Precision@K`` và ``NDCG@K`` trung bình (xem :mod:`app.evaluation`).

Cách dùng nhanh::

    from app.tuning import load_dataset, tune_weights
    dataset = load_dataset("data/eval_dataset.json")
    best = tune_weights(dataset, step=0.05)[0]
    print(best.alpha, best.beta, best.gamma, best.ndcg_at_k)

File dữ liệu mẫu được sinh bằng ``generate_eval_dataset.py``.
"""

from __future__ import annotations

import json
from dataclasses import asdict, dataclass
from datetime import date
from pathlib import Path
from typing import Any, Iterable, Sequence

from app.evaluation import ndcg_at_k, precision_at_k
from app.recommendations import score_candidates

DEFAULT_K = 10


def weight_grid(step: float = 0.05) -> list[tuple[float, float, float]]:
    """Sinh các bộ (α, β, γ) không âm, cộng lại bằng 1, theo bước ``step``."""
    if step <= 0 or step > 1:
        raise ValueError("Bước lưới phải nằm trong (0, 1].")
    steps = round(1.0 / step)
    if steps <= 0 or abs(steps * step - 1.0) > 1e-9:
        raise ValueError("Bước lưới phải chia hết 1 (ví dụ 0.05, 0.1).")
    grid: list[tuple[float, float, float]] = []
    for i in range(steps + 1):
        for j in range(steps - i + 1):
            k = steps - i - j
            grid.append((i / steps, j / steps, k / steps))
    return grid


def load_dataset(path: str | Path) -> dict[str, Any]:
    """Đọc và kiểm tra tối thiểu bộ dữ liệu thử."""
    with Path(path).open("r", encoding="utf-8") as handle:
        dataset = json.load(handle)
    if not isinstance(dataset, dict):
        raise ValueError("Bộ dữ liệu phải là một JSON object.")
    if not dataset.get("jobs") or not dataset.get("queries"):
        raise ValueError("Bộ dữ liệu cần có 'jobs' và 'queries' không rỗng.")
    return dataset


def _as_of(dataset: dict[str, Any]) -> date:
    value = dataset.get("as_of")
    return date.fromisoformat(value) if value else date.today()


def _prepare(dataset: dict[str, Any]) -> tuple[list[dict[str, Any]], date, int, float]:
    """Chuẩn hoá truy vấn thành (profile, jobs kèm sim_semantic, relevance) dùng lại nhiều lần."""
    job_index = {int(job["job_id"]): job for job in dataset["jobs"]}
    queries: list[dict[str, Any]] = []
    for query in dataset["queries"]:
        jobs: list[dict[str, Any]] = []
        relevance: dict[int, float] = {}
        for judgment in query.get("judgments") or []:
            job_id = int(judgment["job_id"])
            job = job_index.get(job_id)
            if job is None:
                continue
            jobs.append({**job, "sim_semantic": judgment.get("sim_semantic", 0.0)})
            relevance[job_id] = float(judgment.get("relevance", 0.0))
        queries.append({
            "profile": query.get("profile") or {},
            "jobs": jobs,
            "relevance": relevance,
        })
    threshold = float(dataset.get("relevant_threshold", 1.0))
    return queries, _as_of(dataset), int(dataset.get("k") or DEFAULT_K), threshold


def evaluate_weights(
    dataset: dict[str, Any],
    alpha: float,
    beta: float,
    gamma: float,
    k: int | None = None,
) -> dict[str, Any]:
    """Chấm một bộ trọng số và trả chỉ số trung bình trên toàn bộ truy vấn."""
    queries, as_of, default_k, threshold = _prepare(dataset)
    top_k = k or default_k
    ndcgs: list[float] = []
    precisions: list[float] = []
    for query in queries:
        ranked = score_candidates(
            query["profile"], query["jobs"], alpha, beta, gamma, as_of=as_of)
        relevances = [query["relevance"].get(item["job_id"], 0.0) for item in ranked]
        ndcgs.append(ndcg_at_k(relevances, top_k))
        precisions.append(precision_at_k(relevances, top_k, threshold))
    count = max(len(queries), 1)
    return {
        "alpha": alpha,
        "beta": beta,
        "gamma": gamma,
        "k": top_k,
        "relevant_threshold": threshold,
        "queries": len(queries),
        "ndcg_at_k": sum(ndcgs) / count,
        "precision_at_k": sum(precisions) / count,
    }


@dataclass(frozen=True)
class WeightScore:
    alpha: float
    beta: float
    gamma: float
    ndcg_at_k: float
    precision_at_k: float

    def to_dict(self) -> dict[str, Any]:
        return asdict(self)


def tune_weights(
    dataset: dict[str, Any],
    step: float = 0.05,
    k: int | None = None,
) -> list[WeightScore]:
    """Duyệt lưới (α, β, γ), trả kết quả tốt nhất trước.

    Xếp theo NDCG@K giảm dần, hoà thì Precision@K giảm dần, rồi tới (α, β, γ) tăng dần
    để kết quả ổn định giữa các lần chạy.
    """
    queries, as_of, default_k, threshold = _prepare(dataset)
    top_k = k or default_k
    results: list[WeightScore] = []
    for alpha, beta, gamma in weight_grid(step):
        ndcgs: list[float] = []
        precisions: list[float] = []
        for query in queries:
            ranked = score_candidates(
                query["profile"], query["jobs"], alpha, beta, gamma, as_of=as_of)
            relevances = [query["relevance"].get(item["job_id"], 0.0) for item in ranked]
            ndcgs.append(ndcg_at_k(relevances, top_k))
            precisions.append(precision_at_k(relevances, top_k, threshold))
        count = max(len(queries), 1)
        results.append(WeightScore(
            alpha=alpha,
            beta=beta,
            gamma=gamma,
            ndcg_at_k=sum(ndcgs) / count,
            precision_at_k=sum(precisions) / count,
        ))
    results.sort(key=lambda item: (
        -item.ndcg_at_k, -item.precision_at_k, item.alpha, item.beta, item.gamma))
    return results


def summarize(results: Sequence[WeightScore], top_n: int = 10) -> str:
    """Bảng văn bản gọn để in ra console."""
    lines = [
        f"{'alpha':>6} {'beta':>6} {'gamma':>6} {'NDCG@K':>10} {'P@K':>10}",
        "-" * 48,
    ]
    for item in results[:top_n]:
        lines.append(
            f"{item.alpha:>6.2f} {item.beta:>6.2f} {item.gamma:>6.2f} "
            f"{item.ndcg_at_k:>10.4f} {item.precision_at_k:>10.4f}")
    return "\n".join(lines)


def compare_with_default(
    dataset: dict[str, Any],
    best: WeightScore,
    default: tuple[float, float, float] = (0.40, 0.40, 0.20),
    k: int | None = None,
) -> dict[str, Any]:
    """So sánh bộ tốt nhất với trọng số mặc định hiện hành."""
    baseline = evaluate_weights(dataset, default[0], default[1], default[2], k)
    return {
        "baseline": baseline,
        "best": best.to_dict(),
        "ndcg_gain": best.ndcg_at_k - baseline["ndcg_at_k"],
        "precision_gain": best.precision_at_k - baseline["precision_at_k"],
    }
