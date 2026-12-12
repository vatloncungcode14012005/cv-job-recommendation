"""CLI tinh chỉnh α, β, γ bằng Precision@K và NDCG@K (M46).

Chạy từ thư mục ``ai-service``::

    python tune_recommender.py
    python tune_recommender.py --step 0.1 --top 15
    python tune_recommender.py --dataset data/eval_dataset.json --out data/tuning_report.json

Nếu chưa có bộ dữ liệu, script sinh mặc định (50 hồ sơ, 250 tin, seed 46) rồi tinh chỉnh.
Kết quả in ra bảng xếp hạng và so sánh bộ tốt nhất với trọng số mặc định 0.60/0.40/0.00.
"""

from __future__ import annotations

import argparse
import json
from pathlib import Path

from app.eval_dataset import generate_dataset
from app.tuning import (
    compare_with_default,
    load_dataset,
    summarize,
    tune_weights,
)

DEFAULT_DATASET = "data/eval_dataset.json"
DEFAULT_REPORT = "data/tuning_report.json"


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Tinh chỉnh trọng số α/β/γ cho gợi ý việc làm.")
    parser.add_argument("--dataset", default=DEFAULT_DATASET, help="Bộ dữ liệu JSON đầu vào.")
    parser.add_argument("--out", default=DEFAULT_REPORT, help="Báo cáo JSON đầu ra.")
    parser.add_argument("--step", type=float, default=0.05, help="Bước lưới (phải chia hết 1).")
    parser.add_argument("--k", type=int, default=None, help="K cho Precision@K/NDCG@K (mặc định theo dataset).")
    parser.add_argument("--top", type=int, default=10, help="Số bộ trọng số in ra bảng.")
    return parser.parse_args()


def ensure_dataset(path: Path) -> dict:
    if path.exists():
        return load_dataset(path)
    dataset = generate_dataset()
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8") as handle:
        json.dump(dataset, handle, ensure_ascii=False, indent=2)
    print(f"Dataset missing, generated default -> {path}")
    return dataset


def main() -> None:
    args = parse_args()
    dataset = ensure_dataset(Path(args.dataset))
    k = args.k or int(dataset.get("k") or 10)

    results = tune_weights(dataset, step=args.step, k=k)
    best = results[0]
    comparison = compare_with_default(dataset, best, k=k)

    print(f"Dataset: {args.dataset} - {comparison['baseline']['queries']} queries - K={k}")
    print(summarize(results, top_n=args.top))
    print()
    print(
        "Best: "
        f"alpha={best.alpha:.2f} beta={best.beta:.2f} gamma={best.gamma:.2f} - "
        f"NDCG@K={best.ndcg_at_k:.4f} - P@K={best.precision_at_k:.4f}"
    )
    print(
        "Vs default 0.60/0.40/0.00: "
        f"dNDCG={comparison['ndcg_gain']:+.4f} - dP={comparison['precision_gain']:+.4f}"
    )

    report = {
        "dataset": str(args.dataset),
        "k": k,
        "step": args.step,
        "best": best.to_dict(),
        "comparison": comparison,
        "top": [item.to_dict() for item in results[: args.top]],
    }
    output = Path(args.out)
    output.parent.mkdir(parents=True, exist_ok=True)
    with output.open("w", encoding="utf-8") as handle:
        json.dump(report, handle, ensure_ascii=False, indent=2)
    print(f"Report written -> {output}")


if __name__ == "__main__":
    main()
