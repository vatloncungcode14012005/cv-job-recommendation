"""Chấm điểm lai hồ sơ ứng viên với tin tuyển dụng (M15/FR-21, FR-22).

Công thức theo thiết kế Phần 1–4:

    score = 100 × m_soft × (α · sim_semantic + β · sim_skill + γ · match_experience)

Trong đó:
- ``sim_semantic`` do backend truyền vào (1 − cosine distance của pgvector).
- ``sim_skill`` là độ phủ kỹ năng có trọng số từ ``tin_ky_nang``.
- ``match_experience`` gộp các khoảng kinh nghiệm chồng lấn rồi so với
  ``min_experience`` và ``job_level`` của tin.
- ``m_soft`` hiệu chỉnh mềm theo lương và địa điểm, giới hạn trong [0.85, 1.0].

Backend vẫn là nơi lọc cứng và lấy Top-30 bằng pgvector (M14); module này chỉ
chấm điểm và sinh danh sách kỹ năng khớp/thiếu. Việc cắt Top-10, ngưỡng 40% và
nhánh dự phòng thuộc M16.
"""

from __future__ import annotations

from datetime import date
from typing import Any, Iterable

from app.job_analysis import normalize

# Trọng số mặc định chốt ngày 2026-12-12 từ thực nghiệm NFR-03 trên 27 CV + 80 tin thật
# (P@10 0.9148, NDCG@10 0.8621) — xem docs/03-san-pham/danh-gia-ai-thuc-nghiem.md.
ALPHA = 0.60
BETA = 0.40
GAMMA = 0.00

SALARY_PENALTY = 0.08
LOCATION_PENALTY = 0.07
WORK_TYPE_PENALTY = 0.05
MIN_SOFT_FACTOR = 0.85

_REMOTE_LOCATIONS = {"remote", "tu xa", "lam viec tu xa", "work from home", "wfh"}

# Số năm tối thiểu gợi ý theo cấp bậc, dùng khi tin không khai báo min_experience.
LEVEL_MIN_YEARS: dict[str, float] = {
    "INTERN": 0.0,
    "JUNIOR": 1.0,
    "MID": 3.0,
    "SENIOR": 5.0,
    "LEAD": 8.0,
}

_DAYS_PER_YEAR = 365.25


def _as_float(value: Any) -> float | None:
    if value is None or value == "":
        return None
    try:
        return float(value)
    except (TypeError, ValueError):
        return None


def _as_date(value: Any) -> date | None:
    if value is None or value == "":
        return None
    if isinstance(value, date):
        return value
    try:
        return date.fromisoformat(str(value)[:10])
    except ValueError:
        return None


def _clamp(value: float, low: float, high: float) -> float:
    return max(low, min(high, value))


def _skill_name_key(name: Any) -> str | None:
    normalized = normalize(str(name or "")).replace(" ", "")
    return normalized or None


def _job_skill_weight(skill: dict) -> int:
    weight = _as_float(skill.get("weight"))
    if weight is None or weight < 1 or weight > 3:
        return 1
    return int(round(weight))


def _skill_score(candidate_skills: Iterable[dict], job_skills: Iterable[dict]) -> tuple[float, list[str], list[str]]:
    """Độ phủ kỹ năng có trọng số + tên kỹ năng khớp/thiếu của tin."""
    candidate_ids: set[int] = set()
    candidate_names: set[str] = set()
    for skill in candidate_skills or []:
        cat_id = skill.get("category_id")
        if cat_id is not None:
            candidate_ids.add(int(cat_id))
        name_key = _skill_name_key(skill.get("name"))
        if name_key is not None:
            candidate_names.add(name_key)

    total_weight = 0
    matched_weight = 0
    matched: list[str] = []
    missing: list[str] = []
    seen: set[str] = set()

    for skill in job_skills or []:
        weight = _job_skill_weight(skill)
        total_weight += weight
        name = str(skill.get("name") or "").strip()
        cat_id = skill.get("category_id")
        name_key = _skill_name_key(name)
        is_matched = (cat_id is not None and int(cat_id) in candidate_ids) or (
            name_key is not None and name_key in candidate_names
        )
        if is_matched:
            matched_weight += weight
            if name and normalize(name) not in seen:
                seen.add(normalize(name))
                matched.append(name)
        elif name and normalize(name) not in seen:
            seen.add(normalize(name))
            missing.append(name)

    if total_weight <= 0:
        return 1.0, matched, missing
    return matched_weight / total_weight, matched, missing


def _merged_experience_years(experiences: Iterable[dict], as_of: date) -> float:
    """Gộp các khoảng kinh nghiệm chồng lấn để không đếm trùng thời gian làm song song."""
    intervals: list[tuple[date, date]] = []
    for experience in experiences or []:
        start = _as_date(experience.get("start_date"))
        end = _as_date(experience.get("end_date")) or as_of
        if start is None:
            continue
        if start > as_of:
            continue
        if end > as_of:
            end = as_of
        if end < start:
            continue
        intervals.append((start, end))

    if not intervals:
        return 0.0

    intervals.sort(key=lambda item: item[0])
    total_days = 0
    current_start, current_end = intervals[0]
    for start, end in intervals[1:]:
        if start <= current_end:
            if end > current_end:
                current_end = end
        else:
            total_days += (current_end - current_start).days
            current_start, current_end = start, end
    total_days += (current_end - current_start).days

    return total_days / _DAYS_PER_YEAR


def _required_years(min_experience: Any, job_level: Any) -> float:
    required = _as_float(min_experience) or 0.0
    level_years = LEVEL_MIN_YEARS.get(str(job_level or "").upper(), 0.0)
    return max(required, level_years)


def match_experience(experiences: Iterable[dict], min_experience: Any, job_level: Any, as_of: date) -> float:
    required = _required_years(min_experience, job_level)
    if required <= 0:
        return 1.0
    actual = _merged_experience_years(experiences, as_of)
    if actual >= required:
        return 1.0
    return _clamp(actual / required, 0.0, 1.0)


def _is_remote_job(job: dict) -> bool:
    work_type = str(job.get("work_type") or "").strip().upper()
    if work_type == "REMOTE":
        return True
    return normalize(str(job.get("location") or "")) in _REMOTE_LOCATIONS


def _location_matches(left: Any, right: Any) -> bool:
    a = normalize(str(left or ""))
    b = normalize(str(right or ""))
    if not a or not b:
        return True
    return a == b or a in b or b in a


def soft_factor(profile: dict, job: dict) -> float:
    """Hệ số hiệu chỉnh mềm theo lương/địa điểm/hình thức làm việc, luôn nằm trong [0.85, 1.0]."""
    factor = 1.0

    desired_salary_min = _as_float(profile.get("desired_salary_min"))
    job_salary_max = _as_float(job.get("salary_max"))
    if desired_salary_min is not None and job_salary_max is not None:
        if job_salary_max < desired_salary_min:
            factor -= SALARY_PENALTY

    if not _is_remote_job(job) and not _location_matches(profile.get("location"), job.get("location")):
        factor -= LOCATION_PENALTY

    profile_work_type = str(profile.get("work_type") or "").strip().upper()
    job_work_type = str(job.get("work_type") or "").strip().upper()
    if profile_work_type and job_work_type and profile_work_type != job_work_type:
        factor -= WORK_TYPE_PENALTY

    return _clamp(factor, MIN_SOFT_FACTOR, 1.0)


def score_job(profile: dict, job: dict, alpha: float, beta: float, gamma: float, as_of: date) -> dict:
    sim_semantic = _clamp(_as_float(job.get("sim_semantic")) or 0.0, 0.0, 1.0)
    sim_skill, matched, missing = _skill_score(profile.get("skills") or [], job.get("skills") or [])
    experience = match_experience(
        profile.get("experiences") or [],
        job.get("min_experience"),
        job.get("job_level"),
        as_of,
    )
    factor = soft_factor(profile, job)

    score = 100.0 * factor * (alpha * sim_semantic + beta * sim_skill + gamma * experience)
    return {
        "job_id": job.get("job_id"),
        "score": round(_clamp(score, 0.0, 100.0), 2),
        "sim_semantic": round(sim_semantic, 4),
        "sim_skill": round(sim_skill, 4),
        "match_experience": round(experience, 4),
        "soft_factor": round(factor, 4),
        "matched_skills": matched,
        "missing_skills": missing,
    }


def score_candidates(
    profile: dict,
    jobs: Iterable[dict],
    alpha: float = ALPHA,
    beta: float = BETA,
    gamma: float = GAMMA,
    as_of: date | None = None,
) -> list[dict]:
    """Chấm toàn bộ Top-30 và trả danh sách giảm dần theo điểm (hoà thì job_id tăng dần)."""
    today = as_of or date.today()
    scored = [score_job(profile, job, alpha, beta, gamma, today) for job in jobs or []]
    scored.sort(key=lambda item: (-item["score"], item["job_id"] if item["job_id"] is not None else 0))
    return scored


def score_profiles(
    job: dict,
    profiles: Iterable[dict],
    alpha: float = ALPHA,
    beta: float = BETA,
    gamma: float = GAMMA,
    as_of: date | None = None,
) -> list[dict]:
    """Chấm một tin với danh sách hồ sơ ứng viên (M32/FR-23), trả giảm dần theo điểm.

    Khác ``score_candidates`` (một hồ sơ × nhiều tin), ở đây ``sim_semantic`` là độ gần giữa
    vector tin và vector từng hồ sơ do backend tính, nên được gắn vào bản sao của tin trước khi
    chấm. Kết quả dùng ``profile_id`` thay cho ``job_id``; hoà điểm thì ``profile_id`` tăng dần.
    """
    today = as_of or date.today()
    scored: list[dict] = []
    for profile in profiles or []:
        target = {**job, "sim_semantic": profile.get("sim_semantic") or 0.0}
        result = score_job(profile, target, alpha, beta, gamma, today)
        scored.append(
            {
                "profile_id": profile.get("profile_id"),
                "score": result["score"],
                "sim_semantic": result["sim_semantic"],
                "sim_skill": result["sim_skill"],
                "match_experience": result["match_experience"],
                "soft_factor": result["soft_factor"],
                "matched_skills": result["matched_skills"],
                "missing_skills": result["missing_skills"],
            }
        )
    scored.sort(key=lambda item: (-item["score"], item["profile_id"] if item["profile_id"] is not None else 0))
    return scored



def weights_valid(alpha: float, beta: float, gamma: float) -> bool:
    values = (alpha, beta, gamma)
    return all(value >= 0 for value in values) and abs(sum(values) - 1.0) <= 1e-6
