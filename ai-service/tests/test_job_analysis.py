import pytest
from fastapi.testclient import TestClient

from app.embeddings import DIMENSION, MODEL_NAME, ModelUnavailableError, get_embedder
from app.job_analysis import extract_skills, normalize
from app.main import app

client = TestClient(app)

PATH = "/internal/v1/job-analysis/extract"

CATALOG = [
    {"name": "Java", "aliases": ["Java SE"]},
    {"name": "Spring Boot", "aliases": ["SpringBoot", "Spring"]},
    {"name": "PostgreSQL", "aliases": ["Postgres", "PSQL"]},
]


class FakeEmbedder:
    """Tránh tải model thật khi chạy test."""

    def __init__(self, error: Exception | None = None) -> None:
        self.error = error
        self.texts: list[str] = []

    def encode(self, text: str) -> list[float]:
        self.texts.append(text)
        if self.error is not None:
            raise self.error
        return [0.02] * DIMENSION


@pytest.fixture()
def fake_embedder():
    embedder = FakeEmbedder()
    app.dependency_overrides[get_embedder] = lambda: embedder
    yield embedder
    app.dependency_overrides.clear()


def test_normalize_removes_vietnamese_accents() -> None:
    assert normalize("Kỹ năng Địa chỉ") == "ky nang dia chi"


def test_extract_skills_prefers_catalog_names_and_aliases() -> None:
    skills = extract_skills(
        required_skills="Java, PostgreSQL, NodeJS",
        description="Ưu tiên ứng viên có kinh nghiệm SpringBoot, làm việc với JavaScript.",
        catalog=CATALOG,
    )

    assert "Java" in skills
    assert "PostgreSQL" in skills
    assert "Spring Boot" in skills
    assert "NodeJS" in skills
    assert "JavaScript" not in skills


def test_extract_skills_keeps_raw_required_skill_not_in_catalog() -> None:
    skills = extract_skills(required_skills="Giao tiếp, Java", description="", catalog=CATALOG)

    assert skills == ["Java", "Giao tiếp"]


def test_analyze_returns_vector_and_extracted_skills(fake_embedder: FakeEmbedder) -> None:
    response = client.post(
        PATH,
        json={
            "job_id": 123,
            "title": "Lập trình viên Java",
            "description": "Xây dựng dịch vụ với Spring Boot.",
            "required_skills": "Java, PostgreSQL",
            "min_experience": 2,
            "job_level": "MID",
            "location": "Hà Nội",
            "work_type": "FULLTIME",
            "industry": "Công nghệ thông tin",
            "skills": ["Java"],
            "skill_catalog": CATALOG,
        },
    )

    assert response.status_code == 200
    body = response.json()
    assert body["dimension"] == DIMENSION == 384
    assert body["model"] == MODEL_NAME
    assert len(body["vector"]) == DIMENSION
    assert "Java" in body["skills"]
    assert "PostgreSQL" in body["skills"]
    assert "Spring Boot" in body["skills"]
    assert body["min_experience"] == 2
    assert body["job_level"] == "MID"
    assert len(fake_embedder.texts) == 1
    assert "Lập trình viên Java" in fake_embedder.texts[0]


@pytest.mark.parametrize(
    "payload",
    [{}, {"title": "", "description": "", "required_skills": "   "}],
)
def test_empty_job_returns_422(fake_embedder: FakeEmbedder, payload: dict) -> None:
    response = client.post(PATH, json=payload)

    assert response.status_code == 422
    assert response.json()["detail"]["code"] == "AI_JOB_TEXT_EMPTY"
    assert fake_embedder.texts == []


def test_model_unavailable_returns_503() -> None:
    app.dependency_overrides[get_embedder] = lambda: FakeEmbedder(ModelUnavailableError("loi"))
    try:
        response = client.post(PATH, json={"title": "Lập trình viên Java"})
    finally:
        app.dependency_overrides.clear()

    assert response.status_code == 503
    assert response.json()["detail"]["code"] == "AI_MODEL_UNAVAILABLE"


def test_requires_service_token_when_configured(
    monkeypatch: pytest.MonkeyPatch, fake_embedder: FakeEmbedder
) -> None:
    monkeypatch.setenv("SERVICE_TOKEN", "secret")

    missing = client.post(PATH, json={"title": "Lập trình viên Java"})
    ok = client.post(
        PATH,
        json={"title": "Lập trình viên Java"},
        headers={"X-Service-Token": "secret"},
    )

    assert missing.status_code == 401
    assert missing.json()["detail"]["code"] == "AI_UNAUTHORIZED"
    assert ok.status_code == 200
