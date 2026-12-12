"""Buoc 4: do chi so AI that (NFR-03) va quet luoi trong so (alpha, beta, gamma).

Chi so:
  - F1 trich xuat ky nang: so sanh ky nang may trich (da khop danh muc) voi nhan vang,
    kem bien the "tinh ca ten rac" (ten khong khop danh muc tinh la du doan sai).
  - Precision@10, Recall@10, NDCG@10 tren bo du lieu that (vector MiniLM that).

Chay tu thu muc ai-service:
    ./.venv/Scripts/python.exe experiment/run_eval.py
Ket qua: data/eval-real/report.json, report.csv, summary.md
"""
from __future__ import annotations

import csv
import json
import sys
from pathlib import Path

AI_DIR = Path(__file__).resolve().parents[1]
ROOT = AI_DIR.parent
DATA = AI_DIR / "data" / "eval-real"
sys.path.insert(0, str(AI_DIR))

from app.evaluation import ndcg_at_k, precision_at_k  # noqa: E402
from app.tuning import weight_grid  # noqa: E402
from app.recommendations import score_candidates  # noqa: E402

DEFAULT_WEIGHTS = (0.60, 0.40, 0.00)  # trọng số chốt ngày 2026-12-12
M46_TUNED_WEIGHTS = (0.55, 0.35, 0.10)
K = 10
THRESHOLD = 1.0


def f1_scores(cv_records: list[dict], gold: dict) -> dict:
    def evaluate(use_raw: bool) -> dict:
        tp = fp = fn = 0
        per_cv = []
        for record in cv_records:
            truth = {item["category_id"] for item in gold.get(record["cv_id"], [])}
            if use_raw:
                predicted = {item["name"] for item in record["predicted_skills"]}
                truth_names = {item["name"] for item in gold.get(record["cv_id"], [])}
                hit = len(predicted & truth_names)
                precision = hit / len(predicted) if predicted else 0.0
                recall = hit / len(truth_names) if truth_names else 0.0
                tp += hit
                fp += len(predicted - truth_names)
                fn += len(truth_names - predicted)
            else:
                predicted = {item["category_id"] for item in record["predicted_skills"]
                             if item["category_id"]}
                hit = len(predicted & truth)
                precision = hit / len(predicted) if predicted else 0.0
                recall = hit / len(truth) if truth else 0.0
                tp += hit
                fp += len(predicted - truth)
                fn += len(truth - predicted)
            per_cv.append({
                "cv_id": record["cv_id"],
                "variant": record["variant"],
                "precision": round(precision, 4),
                "recall": round(recall, 4),
                "f1": round(2 * precision * recall / (precision + recall), 4)
                if precision + recall else 0.0,
                "gold": len(truth),
            })
        micro_precision = tp / (tp + fp) if tp + fp else 0.0
        micro_recall = tp / (tp + fn) if tp + fn else 0.0
        micro_f1 = (2 * micro_precision * micro_recall / (micro_precision + micro_recall)
                    if micro_precision + micro_recall else 0.0)
        return {
            "macro_precision": round(sum(item["precision"] for item in per_cv) / len(per_cv), 4),
            "macro_recall": round(sum(item["recall"] for item in per_cv) / len(per_cv), 4),
            "macro_f1": round(sum(item["f1"] for item in per_cv) / len(per_cv), 4),
            "micro_precision": round(micro_precision, 4),
            "micro_recall": round(micro_recall, 4),
            "micro_f1": round(micro_f1, 4),
            "per_cv": per_cv,
        }

    catalog_level = evaluate(use_raw=False)
    raw_level = evaluate(use_raw=True)
    # theo nhom bien the CV
    by_variant: dict[str, list[float]] = {}
    for item in catalog_level["per_cv"]:
        by_variant.setdefault(item["variant"], []).append(item["f1"])
    catalog_level["by_variant_f1"] = {
        variant: round(sum(values) / len(values), 4) for variant, values in by_variant.items()
    }
    return {"catalog_level": catalog_level, "raw_level": raw_level}


def ranking_metrics(dataset: dict, alpha: float, beta: float, gamma: float) -> dict:
    job_index = {int(job["job_id"]): job for job in dataset["jobs"]}
    as_of = __import__("datetime").date.fromisoformat(dataset["as_of"])
    precisions, recalls, ndcgs = [], [], []
    per_query = []
    for query in dataset["queries"]:
        candidates = []
        relevance = {}
        for judgment in query["judgments"]:
            job = job_index[int(judgment["job_id"])]
            candidates.append({**job, "sim_semantic": judgment["sim_semantic"]})
            relevance[int(judgment["job_id"])] = float(judgment["relevance"])
        ranked = score_candidates(query["profile"], candidates, alpha, beta, gamma, as_of=as_of)
        ranked_relevance = [relevance.get(item["job_id"], 0.0) for item in ranked]
        total_relevant = sum(1 for value in relevance.values() if value >= THRESHOLD)
        found_relevant = sum(1 for value in ranked_relevance[:K] if value >= THRESHOLD)
        precision = precision_at_k(ranked_relevance, K, THRESHOLD)
        recall = found_relevant / total_relevant if total_relevant else 0.0
        ndcg = ndcg_at_k(ranked_relevance, K)
        precisions.append(precision)
        recalls.append(recall)
        ndcgs.append(ndcg)
        per_query.append({
            "query_id": query["query_id"],
            "variant": query["variant"],
            "precision_at_10": round(precision, 4),
            "recall_at_10": round(recall, 4),
            "ndcg_at_10": round(ndcg, 4),
            "top1": ranked[0]["job_id"] if ranked else None,
        })
    count = max(len(precisions), 1)
    return {
        "alpha": alpha, "beta": beta, "gamma": gamma, "k": K,
        "queries": len(precisions),
        "precision_at_10": round(sum(precisions) / count, 4),
        "recall_at_10": round(sum(recalls) / count, 4),
        "ndcg_at_10": round(sum(ndcgs) / count, 4),
        "per_query": per_query,
    }


def main() -> int:
    dataset = json.loads((DATA / "dataset_real.json").read_text(encoding="utf-8"))
    cv_records = json.loads((DATA / "cv_data.json").read_text(encoding="utf-8"))
    gold = json.loads((DATA / "gold_skills.json").read_text(encoding="utf-8"))

    print("== F1 trich xuat ky nang ==")
    extraction = f1_scores(cv_records, gold)
    catalog_level = extraction["catalog_level"]
    raw_level = extraction["raw_level"]
    print(f"   muc danh muc: P={catalog_level['micro_precision']} R={catalog_level['micro_recall']} "
          f"F1={catalog_level['micro_f1']} (macro F1={catalog_level['macro_f1']})")
    print(f"   tinh ca ten rac: P={raw_level['micro_precision']} R={raw_level['micro_recall']} "
          f"F1={raw_level['micro_f1']}")
    print(f"   theo bien the CV: {catalog_level['by_variant_f1']}")

    print("== Do chi so voi bo trong so mac dinh ==")
    baseline = ranking_metrics(dataset, *DEFAULT_WEIGHTS)
    print(f"   P@10={baseline['precision_at_10']} R@10={baseline['recall_at_10']} "
          f"NDCG@10={baseline['ndcg_at_10']}")
    m46 = ranking_metrics(dataset, *M46_TUNED_WEIGHTS)
    print(f"   bo M46 (0.55/0.35/0.10): P@10={m46['precision_at_10']} "
          f"R@10={m46['recall_at_10']} NDCG@10={m46['ndcg_at_10']}")

    print("== Quet luoi alpha/beta/gamma (buoc 0.05) ==")
    grid_results = []
    for alpha, beta, gamma in weight_grid(0.05):
        metrics = ranking_metrics(dataset, alpha, beta, gamma)
        grid_results.append({key: value for key, value in metrics.items() if key != "per_query"})
    grid_results.sort(key=lambda item: (-item["ndcg_at_10"], -item["precision_at_10"]))
    for item in grid_results[:5]:
        print(f"   a={item['alpha']:.2f} b={item['beta']:.2f} g={item['gamma']:.2f} "
              f"-> P@10={item['precision_at_10']} R@10={item['recall_at_10']} "
              f"NDCG@10={item['ndcg_at_10']}")
    best = grid_results[0]

    report = {
        "dataset": {
            "cv": len(cv_records),
            "jobs": len(dataset["jobs"]),
            "pairs": sum(len(query["judgments"]) for query in dataset["queries"]),
            "as_of": dataset["as_of"],
            "label_rule": dataset["label_rule"],
        },
        "extraction_f1": extraction,
        "ranking_baseline": {key: value for key, value in baseline.items() if key != "per_query"},
        "ranking_m46": {key: value for key, value in m46.items() if key != "per_query"},
        "grid": grid_results,
        "best": best,
    }
    (DATA / "report.json").write_text(json.dumps(report, ensure_ascii=False, indent=1),
                                      encoding="utf-8")

    with (DATA / "report.csv").open("w", newline="", encoding="utf-8") as handle:
        writer = csv.writer(handle)
        writer.writerow(["alpha", "beta", "gamma", "precision_at_10", "recall_at_10", "ndcg_at_10"])
        for item in grid_results:
            writer.writerow([item["alpha"], item["beta"], item["gamma"],
                             item["precision_at_10"], item["recall_at_10"], item["ndcg_at_10"]])

    summary = [
        "# Ket qua thuc nghiem AI (NFR-03)",
        "",
        f"- Bo du lieu: {len(cv_records)} CV PDF that, {len(dataset['jobs'])} tin tuyen dung, "
        f"{report['dataset']['pairs']} cap ho so-tin co nhan.",
        f"- Vector: paraphrase-multilingual-MiniLM-L12-v2, 384 chieu, sinh that qua ai-service.",
        "",
        "## 1. Trich xuat ky nang (F1)",
        "",
        "| Muc do | Precision | Recall | F1 |",
        "| --- | --- | --- | --- |",
        f"| Khop danh muc (micro) | {catalog_level['micro_precision']} | "
        f"{catalog_level['micro_recall']} | {catalog_level['micro_f1']} |",
        f"| Khop danh muc (macro) | {catalog_level['macro_precision']} | "
        f"{catalog_level['macro_recall']} | {catalog_level['macro_f1']} |",
        f"| Tinh ca ten rac | {raw_level['micro_precision']} | "
        f"{raw_level['micro_recall']} | {raw_level['micro_f1']} |",
        "",
        "F1 theo bien the CV:",
        "",
        "| Bien the | F1 |",
        "| --- | --- |",
    ]
    for variant, value in catalog_level["by_variant_f1"].items():
        summary.append(f"| {variant} | {value} |")
    summary += [
        "",
        "## 2. Xep hang goi y",
        "",
        "| Bo trong so | Precision@10 | Recall@10 | NDCG@10 |",
        "| --- | --- | --- | --- |",
        f"| Mac dinh 0.60/0.40/0.00 | {baseline['precision_at_10']} | "
        f"{baseline['recall_at_10']} | {baseline['ndcg_at_10']} |",
        f"| M46 0.55/0.35/0.10 | {m46['precision_at_10']} | {m46['recall_at_10']} | "
        f"{m46['ndcg_at_10']} |",
        f"| Tot nhat tren du lieu that {best['alpha']:.2f}/{best['beta']:.2f}/{best['gamma']:.2f} | "
        f"{best['precision_at_10']} | {best['recall_at_10']} | {best['ndcg_at_10']} |",
        "",
        "## 3. Top 5 bo trong so",
        "",
        "| alpha | beta | gamma | Precision@10 | Recall@10 | NDCG@10 |",
        "| --- | --- | --- | --- | --- | --- |",
    ]
    for item in grid_results[:5]:
        summary.append(f"| {item['alpha']:.2f} | {item['beta']:.2f} | {item['gamma']:.2f} | "
                       f"{item['precision_at_10']} | {item['recall_at_10']} | {item['ndcg_at_10']} |")
    (DATA / "summary.md").write_text("\n".join(summary) + "\n", encoding="utf-8")
    print(f"ghi xong report.json, report.csv, summary.md trong {DATA}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
