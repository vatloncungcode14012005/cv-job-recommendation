"""Đo chất lượng xếp hạng gợi ý việc làm (M46): Precision@K và NDCG@K.

Dùng cho bộ dữ liệu thử có nhãn mức độ liên quan (relevance grade) cho từng cặp
hồ sơ–tin. ``Precision@K`` đếm tỉ lệ tin liên quan trong K kết quả đầu; ``NDCG@K``
tính theo gain ``2^rel - 1`` nên quan tâm cả thứ hạng lẫn mức độ liên quan.

Các hàm chỉ nhận danh sách relevance **đã sắp theo thứ hạng dự đoán** (phần tử đầu
là tin được gợi ý cao nhất), nhờ vậy dùng được cho cả luồng hồ sơ → tin (M16) và
tin → hồ sơ (M32).
"""

from __future__ import annotations

import math
from typing import Sequence

DEFAULT_RELEVANT_THRESHOLD = 1.0


def _validate_k(k: int) -> None:
    if k <= 0:
        raise ValueError("K phải là số nguyên dương.")


def dcg(relevances: Sequence[float]) -> float:
    """Discounted Cumulative Gain với gain ``2^rel - 1`` theo vị trí 1-based."""
    total = 0.0
    for index, relevance in enumerate(relevances):
        gain = (2.0 ** float(relevance)) - 1.0
        total += gain / math.log2(index + 2)
    return total


def ndcg_at_k(ranked_relevances: Sequence[float], k: int) -> float:
    """NDCG@K của thứ hạng dự đoán; 0.0 nếu không có tin liên quan nào để chuẩn hoá."""
    _validate_k(k)
    top = list(ranked_relevances)[:k]
    ideal = sorted(ranked_relevances, reverse=True)[:k]
    ideal_dcg = dcg(ideal)
    if ideal_dcg <= 0.0:
        return 0.0
    return dcg(top) / ideal_dcg


def precision_at_k(
    ranked_relevances: Sequence[float],
    k: int,
    threshold: float = DEFAULT_RELEVANT_THRESHOLD,
) -> float:
    """Precision@K: tỉ lệ tin có relevance ≥ ``threshold`` trong K kết quả đầu (chia cho K)."""
    _validate_k(k)
    top = list(ranked_relevances)[:k]
    relevant = sum(1 for relevance in top if relevance >= threshold)
    return relevant / k


def evaluate_ranking(
    ranked_relevances: Sequence[float],
    k: int,
    threshold: float = DEFAULT_RELEVANT_THRESHOLD,
) -> dict[str, float]:
    """Trả cả hai chỉ số cho một truy vấn."""
    return {
        f"precision@{k}": precision_at_k(ranked_relevances, k, threshold),
        f"ndcg@{k}": ndcg_at_k(ranked_relevances, k),
    }
