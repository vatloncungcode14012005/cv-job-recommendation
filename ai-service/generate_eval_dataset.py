"""CLI sinh bộ dữ liệu thử M46.

Chạy từ thư mục ``ai-service``::

    python generate_eval_dataset.py
    python generate_eval_dataset.py --profiles 60 --jobs 300 --seed 7 --out data/eval.json
"""

from __future__ import annotations

import argparse
import json
from pathlib import Path

from app.eval_dataset import DEFAULT_HIDDEN_WEIGHTS, generate_dataset


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Sinh bộ dữ liệu thử cho tinh chỉnh α/β/γ (M46).")
    parser.add_argument("--out", default="data/eval_dataset.json", help="Đường dẫn JSON đầu ra.")
    parser.add_argument("--profiles", type=int, default=50, help="Số hồ sơ ứng viên (truy vấn).")
    parser.add_argument("--jobs", type=int, default=250, help="Số tin tuyển dụng dùng chung.")
    parser.add_argument("--candidates", type=int, default=40, help="Số tin ứng viên mỗi truy vấn.")
    parser.add_argument("--seed", type=int, default=46, help="Seed ngẫu nhiên để tái lập.")
    parser.add_argument("--noise", type=float, default=8.0, help="Nhiễu cộng vào điểm (0–100).")
    parser.add_argument("--as-of", default="2026-12-08", help="Ngày mốc tính kinh nghiệm (YYYY-MM-DD).")
    parser.add_argument("--hidden-alpha", type=float, default=DEFAULT_HIDDEN_WEIGHTS[0])
    parser.add_argument("--hidden-beta", type=float, default=DEFAULT_HIDDEN_WEIGHTS[1])
    parser.add_argument("--hidden-gamma", type=float, default=DEFAULT_HIDDEN_WEIGHTS[2])
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    dataset = generate_dataset(
        num_profiles=args.profiles,
        num_jobs=args.jobs,
        candidates_per_query=args.candidates,
        seed=args.seed,
        hidden_weights=(args.hidden_alpha, args.hidden_beta, args.hidden_gamma),
        noise_points=args.noise,
        as_of=args.as_of,
    )
    output = Path(args.out)
    output.parent.mkdir(parents=True, exist_ok=True)
    with output.open("w", encoding="utf-8") as handle:
        json.dump(dataset, handle, ensure_ascii=False, indent=2)
    print(
        f"Generated {len(dataset['queries'])} queries x "
        f"{len(dataset['queries'][0]['judgments'])} candidate jobs, "
        f"{len(dataset['jobs'])} shared jobs -> {output}"
    )


if __name__ == "__main__":
    main()
