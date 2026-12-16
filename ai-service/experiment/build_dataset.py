"""Buoc 3: dung bo du lieu thuc nghiem that (27 CV + 80 tin) va goi day du pipeline AI.

Goi that cac endpoint cua ai-service dang chay:
  - /internal/v1/cv-analysis/extract        (da lam o experiment/prepare_cv.py)
  - /internal/v1/embeddings/profile         -> vector 384 chieu cua tung CV
  - /internal/v1/job-analysis/extract       -> vector 384 chieu + ky nang cua tung tin

Quy tac gan nhan lien quan R3 (ghi trong bao cao), voi coverage = tong trong so ky nang tin
ma ho so vang (gold) dap ung / tong trong so ky nang cua tin:
  - 3 diem: cung nhom nghe (family) va coverage >= 0.60
  - 2 diem: cung nhom nghe va 0.35 <= coverage < 0.60
  - 1 diem: cung nhom nghe nhung coverage < 0.35, HOAC khac nhom nghe ma coverage >= 0.50
  - 0 diem: cac truong hop con lai

Chay tu thu muc ai-service:
    ./.venv/Scripts/python.exe experiment/build_dataset.py
Ket qua: data/eval-real/dataset_real.json
"""
from __future__ import annotations

import json
import math
import os
import random
import shutil
import subprocess
import sys
from pathlib import Path

import httpx

AI_DIR = Path(__file__).resolve().parents[1]
ROOT = AI_DIR.parent
DATA = AI_DIR / "data" / "eval-real"


def resolve_psql() -> str:
    on_path = shutil.which("psql")
    if on_path:
        return on_path
    found = sorted(Path(r"C:\Program Files\PostgreSQL").glob("*/bin/psql.exe"), reverse=True)
    if found:
        return str(found[0])
    return r"C:\Program Files\PostgreSQL\17\bin\psql.exe"


PSQL = resolve_psql()
SEED = 46
AS_OF = "2026-12-12"

FAMILIES: dict[str, dict] = {
    "ba": {
        "title": "Business Analyst",
        "skills": ["Business Analysis", "SQL", "Agile/Scrum", "Project Management",
                   "Communication", "Microsoft Office", "English", "API Testing",
                   "UI/UX Design", "Problem Solving"],
    },
    "backend": {
        "title": "Backend Developer",
        "skills": ["Java", "Spring Boot", "SQL", "PostgreSQL", "MySQL", "Redis",
                   "Docker", "Git", "JUnit", "Linux", "Kubernetes", "REST API"],
    },
    "frontend": {
        "title": "Frontend Developer",
        "skills": ["React", "JavaScript", "TypeScript", "HTML/CSS", "Tailwind CSS",
                   "Next.js", "Vue.js", "Angular", "Bootstrap", "Figma", "Git"],
    },
    "data": {
        "title": "Data / AI Engineer",
        "skills": ["Python", "SQL", "Pandas", "NumPy", "scikit-learn", "Power BI",
                   "Tableau", "Data Analysis", "Machine Learning", "PyTorch",
                   "TensorFlow", "NLP", "Microsoft Excel", "Deep Learning"],
    },
    "fullstack": {
        "title": "Fullstack Developer",
        "skills": ["Node.js", "Express.js", "React", "TypeScript", "MongoDB", "SQL",
                   "Docker", "Git", "JavaScript", "PostgreSQL", "HTML/CSS"],
    },
    "mobile": {
        "title": "Mobile Developer",
        "skills": ["Flutter", "Kotlin", "Swift", "React Native", "Android", "iOS",
                   "Java", "Git", "Dart"],
    },
    "qa": {
        "title": "QA / Tester",
        "skills": ["Manual Testing", "API Testing", "JUnit", "Selenium",
                   "Unit Testing", "SQL", "Agile/Scrum", "Problem Solving", "Java"],
    },
}

# Khac nhom nghe nhung co ky nang chong lan -> co the van lien quan mot phan.
RELATED = {
    "ba": ["data", "qa"],
    "backend": ["fullstack", "data"],
    "frontend": ["fullstack", "mobile"],
    "data": ["backend", "ba"],
    "fullstack": ["backend", "frontend"],
    "mobile": ["frontend", "fullstack"],
    "qa": ["ba", "backend"],
}

CV_GROUP_TO_FAMILY = {
    "BA": "ba",
    "be": "backend",
    "Data  AI": "data",
    "fe": "frontend",
    "fullstack": "fullstack",
    "Mobile Developer": "mobile",
    "QA  Tester": "qa",
}

JOB_COUNTS = {"ba": 11, "backend": 11, "frontend": 11, "data": 12,
              "fullstack": 11, "mobile": 12, "qa": 12}

LEVELS = ["INTERN", "JUNIOR", "MID"]
LEVEL_MIN_EXPERIENCE = {"INTERN": 0, "JUNIOR": 1, "MID": 3}
LOCATIONS = ["Hà Nội", "TP. Hồ Chí Minh", "Đà Nẵng", "Remote"]
SALARY_MAX = {"INTERN": 8_000_000, "JUNIOR": 18_000_000, "MID": 30_000_000}


def load_env() -> dict[str, str]:
    env: dict[str, str] = {}
    for line in (ROOT / ".env").read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, value = line.split("=", 1)
        env[key.strip()] = value.strip()
    return env


def sql(query: str, env: dict[str, str]) -> str:
    result = subprocess.run(
        [PSQL, "-h", "localhost", "-U", env["DB_USER"], "-d", env["DB_NAME"], "-Atc", query],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
        env={**os.environ, "PGPASSWORD": env["DB_PASSWORD"]},
    )
    if result.returncode != 0:
        raise RuntimeError(f"psql loi: {(result.stderr or '').strip()}")
    return (result.stdout or "").strip()


def load_catalog(env: dict[str, str]) -> list[dict]:
    raw = sql(
        "select json_agg(json_build_object('category_id', category_id, 'name', name, "
        "'aliases', coalesce(aliases, '[]'::jsonb)) order by category_id) "
        "from danh_muc where type = 'SKILL' and is_active",
        env,
    )
    return json.loads(raw)


def cosine(left: list[float], right: list[float]) -> float:
    dot = sum(a * b for a, b in zip(left, right))
    norm_left = math.sqrt(sum(a * a for a in left))
    norm_right = math.sqrt(sum(b * b for b in right))
    if norm_left == 0 or norm_right == 0:
        return 0.0
    return dot / (norm_left * norm_right)


def build_jobs(catalog: list[dict], client: httpx.Client) -> list[dict]:
    id_by_name = {item["name"]: item["category_id"] for item in catalog}
    rng = random.Random(SEED)
    jobs = []
    job_id = 1
    for family, config in FAMILIES.items():
        pool = [name for name in config["skills"] if name in id_by_name]
        for index in range(JOB_COUNTS[family]):
            level = LEVELS[(index + len(jobs)) % len(LEVELS)]
            location = LOCATIONS[(index * 2 + len(jobs)) % len(LOCATIONS)]
            count = rng.randint(3, 5)
            chosen = rng.sample(pool, min(count, len(pool)))
            if rng.random() < 0.3:
                related = RELATED[family]
                other_pool = [name for name in FAMILIES[rng.choice(related)]["skills"]
                              if name in id_by_name and name not in chosen]
                if other_pool:
                    chosen.append(rng.choice(other_pool))
            weights = [3] + [2] * max(len(chosen) - 1, 0)
            title = f"{config['title']} ({level.title()})"
            description = (
                f"Chung toi tuyen {config['title']} muc {level}. "
                f"Cong viec yeu cau {', '.join(chosen)}. "
                f"Dia diem lam viec: {location}."
            )
            body = {
                "job_id": job_id,
                "title": title,
                "description": description,
                "required_skills": ", ".join(chosen),
                "skills": chosen,
                "min_experience": LEVEL_MIN_EXPERIENCE[level],
                "job_level": level,
                "location": location,
                "work_type": "FULLTIME",
                "industry": "Cong nghe thong tin",
                "skill_catalog": catalog,
            }
            response = client.post("/internal/v1/job-analysis/extract", json=body)
            if response.status_code >= 400:
                raise RuntimeError(f"job-analysis loi {job_id}: {response.status_code} {response.text[:200]}")
            data = response.json()
            jobs.append({
                "job_id": job_id,
                "family": family,
                "title": title,
                "description": description,
                "job_level": data.get("job_level") or level,
                "min_experience": data.get("min_experience"),
                "location": location,
                "salary_max": SALARY_MAX[level],
                "work_type": "FULLTIME",
                "skills": [
                    {"category_id": id_by_name[name], "name": name, "weight": weights[pos]}
                    for pos, name in enumerate(chosen)
                ],
                "vector": data["vector"],
            })
            job_id += 1
    return jobs


def relevance_grade(same_family: bool, coverage: float) -> int:
    if same_family:
        if coverage >= 0.60:
            return 3
        if coverage >= 0.35:
            return 2
        return 1
    return 1 if coverage >= 0.50 else 0


def main() -> int:
    env = load_env()
    base = env.get("AI_SERVICE_URL", "http://localhost:8000")
    headers = {"X-Service-Token": env.get("SERVICE_TOKEN", "")}
    catalog = load_catalog(env)
    cv_records = json.loads((DATA / "cv_data.json").read_text(encoding="utf-8"))
    gold = json.loads((DATA / "gold_skills.json").read_text(encoding="utf-8"))

    with httpx.Client(base_url=base, timeout=300.0, headers=headers) as client:
        print("== Sinh 80 tin tuyen dung + vector that ==")
        jobs = build_jobs(catalog, client)
        print(f"   xong {len(jobs)} tin, {len(jobs[0]['vector'])} chieu")

        print("== Sinh vector that cho 27 CV ==")
        vectors = {}
        for record in cv_records:
            response = client.post("/internal/v1/embeddings/profile", json={"text": record["text"]})
            if response.status_code >= 400:
                raise RuntimeError(f"embeddings loi {record['cv_id']}: {response.status_code}")
            data = response.json()
            if data.get("dimension") != 384:
                raise RuntimeError(f"vector sai so chieu: {data.get('dimension')}")
            vectors[record["cv_id"]] = data["vector"]
        print(f"   xong {len(vectors)} vector 384 chieu")

    queries = []
    for record in cv_records:
        cv_id = record["cv_id"]
        family = CV_GROUP_TO_FAMILY[record["group"]]
        profile_skills = gold.get(cv_id) or []
        profile_skill_ids = {item["category_id"] for item in profile_skills}
        profile = {
            "profile_id": int(cv_id[2:]),
            "location": None,
            "desired_salary_min": None,
            "work_type": None,
            "skills": profile_skills,
            "experiences": [
                {"start_date": exp.get("start_date"), "end_date": exp.get("end_date")}
                for exp in record.get("experiences") or []
            ],
        }
        judgments = []
        for job in jobs:
            job_skill_ids = {item["category_id"] for item in job["skills"]}
            total_weight = sum(item["weight"] for item in job["skills"])
            hit_weight = sum(item["weight"] for item in job["skills"]
                             if item["category_id"] in profile_skill_ids)
            coverage = hit_weight / total_weight if total_weight else 0.0
            sim_semantic = cosine(vectors[cv_id], job["vector"])
            judgments.append({
                "job_id": job["job_id"],
                "sim_semantic": round(sim_semantic, 6),
                "coverage": round(coverage, 4),
                "same_family": job["family"] == family,
                "relevance": relevance_grade(job["family"] == family, coverage),
            })
        queries.append({
            "query_id": cv_id,
            "family": family,
            "source_file": record["file"],
            "variant": f"{record['group']}/{record['variant']}",
            "profile": profile,
            "judgments": judgments,
        })

    for job in jobs:
        job.pop("vector", None)
    dataset = {
        "version": 1,
        "description": "Bo du lieu thuc nghiem that: 27 CV PDF + 80 tin, vector MiniLM that",
        "as_of": AS_OF,
        "k": 10,
        "relevant_threshold": 1.0,
        "seed": SEED,
        "label_rule": "R3: same_family + coverage (xem experiment/build_dataset.py)",
        "jobs": [{key: value for key, value in job.items()} for job in jobs],
        "queries": queries,
    }
    (DATA / "dataset_real.json").write_text(
        json.dumps(dataset, ensure_ascii=False, indent=1), encoding="utf-8")
    graded = [judgment["relevance"] for query in queries for judgment in query["judgments"]]
    print(f"ghi xong {DATA / 'dataset_real.json'}: {len(jobs)} tin, {len(queries)} ho so, "
          f"{len(graded)} cap co nhan")
    print(f"phan bo nhan: 3={graded.count(3)} 2={graded.count(2)} 1={graded.count(1)} 0={graded.count(0)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
