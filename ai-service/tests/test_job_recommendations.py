from datetime import date

import pytest
from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)

PATH = "/internal/v1/recommendations/job"

AS_OF = date(2026, 12, 7)


def job(**overrides) -> dict:
    base = {
        "job_id": 5,
        "location": "Hà Nội",
        "salary_max": 30_000_000,
        "min_experience": 2,
        "job_level": "MID",
        "skills": [{"category_id": 1, "name": "Java", "weight": 3}],
    }
    base.update(overrides)
    return base


def profile(**overrides) -> dict:
    base = {
        "sim_semantic": 0.0,
        "location": None,
        "desired_salary_min": None,
        "skills": [],
        "experiences": [],
    }
    base.update(overrides)
    return base


def payload(profiles: list[dict], **overrides) -> dict:
    body = {
        "job": job(),
        "profiles": profiles,
        "as_of": AS_OF.isoformat(),
    }
    body.update(overrides)
    return body


def test_scores_and_orders_candidates_by_score() -> None:
    body = payload(
        [
            profile(
                profile_id=11,
                sim_semantic=0.2,
                location="Đà Nẵng",
                desired_salary_min=50_000_000,
            ),
            profile(
                profile_id=10,
                sim_semantic=0.8,
                location="Hà Nội",
                desired_salary_min=20_000_000,
                skills=[{"category_id": 1, "name": "Java"}],
                experiences=[{"start_date": "2018-01-01", "end_date": "2023-01-01"}],
            ),
        ]
    )

    response = client.post(PATH, json=body)

    assert response.status_code == 200
    items = response.json()["items"]
    assert [item["profile_id"] for item in items] == [10, 11]
    assert items[0]["score"] == 88.0
    assert items[0]["matched_skills"] == ["Java"]
    assert items[0]["missing_skills"] == []
    assert items[1]["score"] == 10.2
    assert items[1]["matched_skills"] == []
    assert items[1]["missing_skills"] == ["Java"]


def test_matches_candidate_skill_without_category_id_against_job_skill_with_id() -> None:
    body = payload(
        [
            profile(
                profile_id=10,
                sim_semantic=0.8,
                location="Hà Nội",
                skills=[{"category_id": None, "name": "Java"}],
                experiences=[{"start_date": "2018-01-01", "end_date": "2023-01-01"}],
            )
        ]
    )

    response = client.post(PATH, json=body)

    assert response.status_code == 200
    items = response.json()["items"]
    assert items[0]["sim_skill"] == 1.0
    assert items[0]["matched_skills"] == ["Java"]
    assert items[0]["missing_skills"] == []
    assert items[0]["score"] == 88.0


def test_returns_empty_items_when_no_profiles() -> None:
    response = client.post(PATH, json=payload([]))

    assert response.status_code == 200
    assert response.json()["items"] == []


def test_rejects_invalid_weights() -> None:
    response = client.post(PATH, json=payload([], alpha=0.5, beta=0.5, gamma=0.5))

    assert response.status_code == 422
    assert response.json()["detail"]["code"] == "AI_RECO_INVALID_WEIGHTS"


def test_endpoint_requires_service_token_when_configured(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("SERVICE_TOKEN", "secret")

    missing = client.post(PATH, json=payload([]))
    ok = client.post(PATH, json=payload([]), headers={"X-Service-Token": "secret"})

    assert missing.status_code == 401
    assert missing.json()["detail"]["code"] == "AI_UNAUTHORIZED"
    assert ok.status_code == 200


def test_remote_job_does_not_penalize_candidate_location_and_checks_work_type() -> None:
    body = {
        "job": job(location="Hồ Chí Minh", work_type="REMOTE"),
        "profiles": [
            profile(
                profile_id=10,
                sim_semantic=0.8,
                location="Hà Nội",
                work_type="REMOTE",
                skills=[{"category_id": 1, "name": "Java"}],
                experiences=[{"start_date": "2018-01-01", "end_date": "2023-01-01"}],
            ),
            profile(
                profile_id=11,
                sim_semantic=0.8,
                location="Hà Nội",
                work_type="FULLTIME",
                skills=[{"category_id": 1, "name": "Java"}],
                experiences=[{"start_date": "2018-01-01", "end_date": "2023-01-01"}],
            ),
        ],
        "as_of": AS_OF.isoformat(),
    }

    response = client.post(PATH, json=body)

    assert response.status_code == 200
    items = response.json()["items"]
    assert items[0]["profile_id"] == 10
    assert items[0]["soft_factor"] == 1.0
    assert items[1]["profile_id"] == 11
    assert items[1]["soft_factor"] == 0.95
