from datetime import date

import pytest
from fastapi.testclient import TestClient

from app.main import app
from app.recommendations import (
    match_experience,
    score_candidates,
    score_job,
    soft_factor,
    weights_valid,
)

client = TestClient(app)

PATH = "/internal/v1/recommendations/candidate"

AS_OF = date(2026, 12, 7)


def experience(start: str, end: str | None) -> dict:
    return {"start_date": start, "end_date": end}


def skill(category_id: int | None, name: str, weight: int | None = None) -> dict:
    return {"category_id": category_id, "name": name, "weight": weight}


def job(**overrides) -> dict:
    base = {
        "job_id": 1,
        "sim_semantic": 0.8,
        "min_experience": None,
        "job_level": None,
        "location": None,
        "salary_max": None,
        "skills": [],
    }
    base.update(overrides)
    return base


def profile(**overrides) -> dict:
    base = {"location": None, "desired_salary_min": None, "skills": [], "experiences": []}
    base.update(overrides)
    return base


def test_score_uses_hybrid_formula() -> None:
    scored = score_job(
        profile(
            location="Hà Nội",
            skills=[skill(1, "Java")],
            experiences=[experience("2018-01-01", "2023-01-01")],
        ),
        job(
            location="Hà Nội",
            min_experience=2,
            job_level="MID",
            skills=[skill(1, "Java", 3)],
        ),
        alpha=0.40,
        beta=0.40,
        gamma=0.20,
        as_of=AS_OF,
    )

    assert scored["sim_semantic"] == 0.8
    assert scored["sim_skill"] == 1.0
    assert scored["match_experience"] == 1.0
    assert scored["soft_factor"] == 1.0
    assert scored["score"] == 92.0


def test_skill_score_uses_skill_weights() -> None:
    scored = score_job(
        profile(skills=[skill(1, "Java")]),
        job(skills=[skill(1, "Java", 3), skill(2, "Docker", 1)]),
        0.40,
        0.40,
        0.20,
        AS_OF,
    )

    assert scored["sim_skill"] == 0.75
    assert scored["matched_skills"] == ["Java"]
    assert scored["missing_skills"] == ["Docker"]


def test_skill_matches_by_category_even_when_names_differ() -> None:
    scored = score_job(
        profile(skills=[skill(12, "JS")]),
        job(skills=[skill(12, "JavaScript", 2)]),
        0.40,
        0.40,
        0.20,
        AS_OF,
    )

    assert scored["sim_skill"] == 1.0
    assert scored["matched_skills"] == ["JavaScript"]


def test_skill_match_without_category_falls_back_to_normalized_name() -> None:
    scored = score_job(
        profile(skills=[skill(None, "SpringBoot")]),
        job(skills=[skill(None, "spring boot", 2)]),
        0.40,
        0.40,
        0.20,
        AS_OF,
    )

    assert scored["sim_skill"] == 1.0


def test_skill_matches_by_name_when_only_job_has_category_id() -> None:
    scored = score_job(
        profile(skills=[skill(None, "Java")]),
        job(skills=[skill(1, "Java", 3), skill(2, "Docker", 1)]),
        0.40,
        0.40,
        0.20,
        AS_OF,
    )

    assert scored["sim_skill"] == 0.75
    assert scored["matched_skills"] == ["Java"]
    assert scored["missing_skills"] == ["Docker"]


def test_empty_job_skills_do_not_penalize() -> None:
    scored = score_job(profile(), job(skills=[]), 0.40, 0.40, 0.20, AS_OF)

    assert scored["sim_skill"] == 1.0


def test_experience_interval_merge_avoids_double_count() -> None:
    years = match_experience(
        [
            experience("2019-01-01", "2021-01-01"),
            experience("2020-01-01", "2022-01-01"),
        ],
        min_experience=4,
        job_level=None,
        as_of=AS_OF,
    )

    assert years == pytest.approx(0.75, abs=0.01)


def test_experience_full_when_meeting_requirement() -> None:
    assert match_experience([experience("2018-01-01", None)], 5, "SENIOR", AS_OF) == 1.0


def test_experience_level_baseline_used_when_min_experience_missing() -> None:
    years = match_experience([experience("2021-01-01", "2022-01-01")], None, "MID", AS_OF)

    assert years == pytest.approx(1.0 / 3.0, abs=0.01)


def test_soft_factor_applies_salary_and_location_penalties() -> None:
    factor = soft_factor(
        {"location": "Hà Nội", "desired_salary_min": 30_000_000},
        {"location": "Hồ Chí Minh", "salary_max": 20_000_000},
    )

    assert factor == pytest.approx(0.85)


def test_soft_factor_location_is_accent_insensitive() -> None:
    factor = soft_factor({"location": "Ha Noi"}, {"location": "Hà Nội"})

    assert factor == 1.0


def test_soft_factor_keeps_floor_at_minimum() -> None:
    factor = soft_factor(
        {"location": "Hà Nội", "desired_salary_min": 30_000_000},
        {"location": "Đà Nẵng", "salary_max": 10_000_000},
    )

    assert factor == pytest.approx(0.85)


def test_sim_semantic_is_clamped_to_zero() -> None:
    scored = score_job(profile(), job(sim_semantic=-0.3), 0.40, 0.40, 0.20, AS_OF)

    assert scored["sim_semantic"] == 0.0


def test_items_sorted_by_score_then_job_id() -> None:
    items = score_candidates(
        profile(skills=[skill(1, "Java")], experiences=[experience("2018-01-01", None)]),
        [
            job(job_id=9, sim_semantic=0.5, skills=[skill(1, "Java", 1)]),
            job(job_id=3, sim_semantic=0.9, skills=[skill(1, "Java", 1)]),
            job(job_id=1, sim_semantic=0.9, skills=[skill(1, "Java", 1)]),
        ],
        as_of=AS_OF,
    )

    assert [item["job_id"] for item in items] == [1, 3, 9]


def test_weights_valid() -> None:
    assert weights_valid(0.40, 0.40, 0.20)
    assert not weights_valid(0.40, 0.40, 0.30)
    assert not weights_valid(-0.1, 0.9, 0.2)


def test_endpoint_returns_scored_items() -> None:
    response = client.post(
        PATH,
        json={
            "profile": {
                "location": "Hà Nội",
                "skills": [{"category_id": 1, "name": "Java"}],
                "experiences": [{"start_date": "2018-01-01", "end_date": "2023-01-01"}],
            },
            "jobs": [
                {
                    "job_id": 5,
                    "sim_semantic": 0.8,
                    "min_experience": 2,
                    "job_level": "MID",
                    "location": "Hà Nội",
                    "skills": [{"category_id": 1, "name": "Java", "weight": 3}],
                }
            ],
            "as_of": AS_OF.isoformat(),
        },
    )

    assert response.status_code == 200
    body = response.json()
    assert body["alpha"] == 0.6
    assert body["items"][0]["job_id"] == 5
    assert body["items"][0]["score"] == 88.0
    assert body["items"][0]["matched_skills"] == ["Java"]


def test_endpoint_returns_empty_items_when_no_jobs() -> None:
    response = client.post(PATH, json={"profile": {}})

    assert response.status_code == 200
    assert response.json()["items"] == []


def test_endpoint_rejects_invalid_weights() -> None:
    response = client.post(PATH, json={"profile": {}, "alpha": 0.5, "beta": 0.5, "gamma": 0.5})

    assert response.status_code == 422
    assert response.json()["detail"]["code"] == "AI_RECO_INVALID_WEIGHTS"


def test_endpoint_requires_service_token_when_configured(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("SERVICE_TOKEN", "secret")

    missing = client.post(PATH, json={"profile": {}})
    ok = client.post(PATH, json={"profile": {}}, headers={"X-Service-Token": "secret"})

    assert missing.status_code == 401
    assert missing.json()["detail"]["code"] == "AI_UNAUTHORIZED"
    assert ok.status_code == 200


def test_soft_factor_does_not_penalize_remote_job_for_location() -> None:
    factor_by_work_type = soft_factor(
        {"location": "Hà Nội", "work_type": "REMOTE"},
        {"location": "Hồ Chí Minh", "work_type": "REMOTE"},
    )
    factor_by_location = soft_factor(
        {"location": "Hà Nội"},
        {"location": "Remote"},
    )

    assert factor_by_work_type == 1.0
    assert factor_by_location == 1.0


def test_soft_factor_penalizes_work_type_mismatch_and_clamps_floor() -> None:
    mismatch = soft_factor(
        {"location": "Hà Nội", "work_type": "REMOTE"},
        {"location": "Hà Nội", "work_type": "FULLTIME"},
    )
    clamped = soft_factor(
        {"location": "Hà Nội", "desired_salary_min": 30_000_000, "work_type": "REMOTE"},
        {"location": "Đà Nẵng", "salary_max": 10_000_000, "work_type": "FULLTIME"},
    )

    assert mismatch == pytest.approx(0.95)
    assert clamped == pytest.approx(0.85)
