"""So sanh so tin dat nguong 50 diem (cua M16) giua bo trong so cu va moi."""
import json
import pathlib
import sys
from datetime import date

AI_DIR = pathlib.Path(__file__).resolve().parents[1]
sys.path.insert(0, str(AI_DIR))
from app.recommendations import score_candidates  # noqa: E402

DATA = AI_DIR / "data" / "eval-real" / "dataset_real.json"
row = json.loads(DATA.read_text(encoding="utf-8"))
as_of = date.fromisoformat(row["as_of"])
jobs_by_id = {job["job_id"]: job for job in row["jobs"]}

for name, weights in (("cu 0.40/0.40/0.20", (0.40, 0.40, 0.20)), ("moi 0.60/0.40/0.00", (0.60, 0.40, 0.00))):
    counts = []
    tops = []
    for query in row["queries"]:
        candidates = []
        for j in query["judgments"]:
            job = dict(jobs_by_id[j["job_id"]])
            job["sim_semantic"] = j["sim_semantic"]
            candidates.append(job)
        scored = score_candidates(query["profile"], candidates, *weights, as_of=as_of)
        counts.append(sum(1 for s in scored[:10] if s["score"] >= 50))
        tops.append(scored[0]["score"] if scored else 0)
    print(f"{name}: so tin >=50 diem, trung binh {sum(counts)/len(counts):.2f}/ho so "
          f"(min {min(counts)}, max {max(counts)}); diem cao nhat trung binh {sum(tops)/len(tops):.1f}")
