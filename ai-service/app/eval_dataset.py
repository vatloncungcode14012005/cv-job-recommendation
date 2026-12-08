"""Sinh bộ dữ liệu thử có nhãn cho M46 (Precision@10, NDCG@10).

Dữ liệu thật của đồ án chưa có, nên module này sinh dữ liệu tổng hợp **có kiểm soát**:
mỗi hồ sơ và tin thuộc một nhóm nghề (backend/frontend/data/devops/mobile), có kỹ năng,
kinh nghiệm, mức lương, địa điểm. Độ liên quan 0–3 của từng cặp được tính từ một bộ
trọng số ẩn (mặc định 0.50/0.35/0.15, khác trọng số mặc định 0.40/0.40/0.20) cộng
nhiễu, để bộ tinh chỉnh có tín hiệu thật để học thay vì tự quay về mặc định.

Cùng một ``seed`` luôn sinh ra đúng một bộ dữ liệu — phù hợp để tái lập thí nghiệm.
Quy mô gợi ý theo roadmap: 50 hồ sơ, 250 tin; mỗi truy vấn xét 40 tin ứng viên.
"""

from __future__ import annotations

import random
from datetime import date, timedelta
from typing import Any

from app.recommendations import score_job

SKILL_NAMES: dict[int, str] = {
    1: "Java", 2: "Spring Boot", 3: "SQL", 4: "Docker", 5: "REST API",
    6: "JavaScript", 7: "React", 8: "CSS", 9: "TypeScript", 10: "HTML",
    11: "Python", 12: "Pandas", 13: "Machine Learning", 14: "Spark", 15: "Linux",
    16: "Kubernetes", 17: "AWS", 18: "CI/CD", 19: "Kotlin", 20: "Swift",
    21: "Android", 22: "iOS", 23: "Flutter",
}

FAMILIES: dict[str, list[int]] = {
    "backend": [1, 2, 3, 4, 5],
    "frontend": [6, 7, 8, 9, 10],
    "data": [11, 12, 3, 13, 14],
    "devops": [15, 4, 16, 17, 18],
    "mobile": [19, 20, 21, 22, 23],
}

RELATED_FAMILIES: dict[str, list[str]] = {
    "backend": ["devops", "data"],
    "frontend": ["mobile"],
    "data": ["backend", "devops"],
    "devops": ["backend", "data"],
    "mobile": ["frontend"],
}

LOCATIONS = ["Hà Nội", "Hồ Chí Minh", "Đà Nẵng", "Remote", "Cần Thơ"]
LEVELS = ["INTERN", "JUNIOR", "MID", "SENIOR", "LEAD"]
LEVEL_MIN_EXPERIENCE = [None, 0, 1, 2, 3, 5]

DEFAULT_AS_OF = "2026-12-08"
DEFAULT_HIDDEN_WEIGHTS = (0.50, 0.35, 0.15)

GRADE_THRESHOLDS = ((70.0, 3), (50.0, 2), (30.0, 1))


def _skill(category_id: int) -> dict[str, Any]:
    return {"category_id": category_id, "name": SKILL_NAMES[category_id]}


def _jaccard(left: set[int], right: set[int]) -> float:
    if not left and not right:
        return 0.0
    union = left | right
    return len(left & right) / len(union) if union else 0.0


def _semantic_similarity(
    profile_family: str,
    job_family: str,
    profile_skills: set[int],
    job_skills: set[int],
    rng: random.Random,
) -> float:
    if profile_family == job_family:
        family_match = 1.0
    elif job_family in RELATED_FAMILIES.get(profile_family, []):
        family_match = 0.45
    else:
        family_match = 0.15
    value = 0.6 * family_match + 0.4 * _jaccard(profile_skills, job_skills)
    value += rng.uniform(-0.15, 0.15)
    return max(0.0, min(1.0, value))


def _grade(utility: float) -> int:
    for threshold, grade in GRADE_THRESHOLDS:
        if utility >= threshold:
            return grade
    return 0


def _experiences(rng: random.Random, as_of: date) -> list[dict[str, Any]]:
    years = rng.choice([0.0, 0.5, 1.0, 2.0, 3.0, 5.0, 7.0, 9.0])
    if years <= 0:
        return []
    if rng.random() < 0.35:
        return [{
            "start_date": (as_of - timedelta(days=round(years * 365.25))).isoformat(),
            "end_date": None,
        }]
    split = round(years * 0.6, 1) or 0.5
    first_start = as_of - timedelta(days=round(years * 365.25))
    first_end = as_of - timedelta(days=round((years - split) * 365.25))
    second_start = first_end - timedelta(days=180)
    return [
        {"start_date": first_start.isoformat(), "end_date": first_end.isoformat()},
        {"start_date": second_start.isoformat(), "end_date": None},
    ]


def generate_dataset(
    num_profiles: int = 50,
    num_jobs: int = 250,
    candidates_per_query: int = 40,
    seed: int = 46,
    hidden_weights: tuple[float, float, float] = DEFAULT_HIDDEN_WEIGHTS,
    noise_points: float = 8.0,
    as_of: str = DEFAULT_AS_OF,
) -> dict[str, Any]:
    """Sinh bộ dữ liệu thử tất định theo ``seed``."""
    if num_profiles <= 0 or num_jobs <= 0 or candidates_per_query <= 0:
        raise ValueError("Số hồ sơ, số tin và số ứng viên mỗi truy vấn phải dương.")
    if candidates_per_query < 10:
        raise ValueError("Cần ít nhất 10 tin ứng viên mỗi truy vấn để đo NDCG@10.")

    rng = random.Random(seed)
    as_of_date = date.fromisoformat(as_of)
    hidden_alpha, hidden_beta, hidden_gamma = hidden_weights

    jobs: list[dict[str, Any]] = []
    job_family: dict[int, str] = {}
    for job_id in range(1, num_jobs + 1):
        family = rng.choice(list(FAMILIES))
        job_family[job_id] = family
        skill_ids = rng.sample(FAMILIES[family], rng.randint(3, len(FAMILIES[family])))
        jobs.append({
            "job_id": job_id,
            "job_level": rng.choice(LEVELS),
            "min_experience": rng.choice(LEVEL_MIN_EXPERIENCE),
            "location": rng.choice(LOCATIONS),
            "salary_max": rng.choice(
                [10_000_000, 15_000_000, 20_000_000, 30_000_000, 40_000_000, 60_000_000]),
            "skills": [
                {**_skill(skill_id), "weight": rng.randint(1, 3)}
                for skill_id in skill_ids
            ],
        })

    queries: list[dict[str, Any]] = []
    for profile_id in range(1, num_profiles + 1):
        family = rng.choice(list(FAMILIES))
        skill_ids = set(rng.sample(FAMILIES[family], rng.randint(3, len(FAMILIES[family]))))
        for other in RELATED_FAMILIES.get(family, []):
            if rng.random() < 0.4:
                skill_ids.add(rng.choice(FAMILIES[other]))
        profile = {
            "profile_id": profile_id,
            "location": rng.choice(LOCATIONS),
            "desired_salary_min": rng.choice(
                [8_000_000, 12_000_000, 18_000_000, 25_000_000, 35_000_000, 50_000_000]),
            "skills": [_skill(skill_id) for skill_id in sorted(skill_ids)],
            "experiences": _experiences(rng, as_of_date),
        }
        profile_skill_ids = set(skill_ids)

        same_family = [jid for jid, fam in job_family.items() if fam == family]
        same_count = min(len(same_family), max(5, candidates_per_query // 3))
        chosen = set(rng.sample(same_family, same_count))
        while len(chosen) < candidates_per_query:
            chosen.add(rng.randint(1, num_jobs))

        judgments: list[dict[str, Any]] = []
        for job_id in sorted(chosen):
            job = jobs[job_id - 1]
            job_skill_ids = {skill["category_id"] for skill in job["skills"]}
            sim_semantic = _semantic_similarity(
                family, job_family[job_id], profile_skill_ids, job_skill_ids, rng)
            target = {**job, "sim_semantic": sim_semantic}
            scored = score_job(
                profile, target, hidden_alpha, hidden_beta, hidden_gamma, as_of_date)
            utility = max(0.0, min(100.0, scored["score"] + rng.uniform(-noise_points, noise_points)))
            judgments.append({
                "job_id": job_id,
                "sim_semantic": round(sim_semantic, 4),
                "relevance": _grade(utility),
                "_utility": utility,
            })

        # Bảo đảm mỗi truy vấn có vài tin liên quan để NDCG/IDCG không suy biến.
        relevant = [judgment for judgment in judgments if judgment["relevance"] >= 1]
        if len(relevant) < 3:
            for judgment in sorted(judgments, key=lambda item: item["_utility"], reverse=True)[:3]:
                judgment["relevance"] = max(judgment["relevance"], 2)

        for judgment in judgments:
            judgment.pop("_utility", None)
        queries.append({
            "query_id": f"q{profile_id}",
            "profile": profile,
            "judgments": judgments,
        })

    jobs.sort(key=lambda job: job["job_id"])
    return {
        "version": 1,
        "description": "Bộ dữ liệu tổng hợp M46 (sinh tất định theo seed)",
        "as_of": as_of,
        "k": 10,
        "relevant_threshold": 2.0,
        "seed": seed,
        "hidden_weights": {
            "alpha": hidden_alpha, "beta": hidden_beta, "gamma": hidden_gamma,
        },
        "jobs": jobs,
        "queries": queries,
    }
