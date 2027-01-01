import pytest
from fastapi.testclient import TestClient

from app.embeddings import DIMENSION, MODEL_NAME, ModelUnavailableError, get_embedder
from app.job_analysis import (
    extract_job_level,
    extract_min_experience,
    extract_skills,
    merge_skills,
    normalize,
)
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


def test_extract_skills_does_not_false_match_vietnamese_diacritics() -> None:
    catalog = [
        {"name": "Go", "aliases": ["Golang"]},
        {"name": "Business Analysis", "aliases": ["BA", "Phân tích nghiệp vụ"]},
        {"name": "Google Analytics", "aliases": ["GA", "GA4"]},
    ]
    skills = extract_skills(
        required_skills="gỡ lỗi",
        description="Cần biết gỡ lỗi, gõ nhanh, có ba năm kinh nghiệm gần ga Hà Nội.",
        catalog=catalog,
    )

    assert "Go" not in skills
    assert "Business Analysis" not in skills
    assert "Google Analytics" not in skills


def test_extract_skills_distinguishes_csharp_dotnet_and_cpp() -> None:
    catalog = [
        {"name": "C#", "aliases": ["C Sharp"]},
        {"name": "C/C++", "aliases": ["C", "C++"]},
        {"name": ".NET", "aliases": ["ASP.NET", "Dotnet"]},
    ]
    skills = extract_skills(
        required_skills="",
        description="Lập trình viên C# và .NET, xây dựng hệ thống backend.",
        catalog=[{"name": "C#", "aliases": ["C Sharp"]}, {"name": "C/C++", "aliases": ["C"]}, {"name": ".NET", "aliases": ["Dotnet"]}],
    )

    assert skills == ["C#", ".NET"]

    skills_with_cpp = extract_skills(
        required_skills="Go, C++, BA, SQL",
        description="",
        catalog=catalog + [{"name": "Go", "aliases": []}, {"name": "Business Analysis", "aliases": ["BA"]}, {"name": "SQL", "aliases": []}],
    )
    assert set(skills_with_cpp) == {"Go", "C/C++", "Business Analysis", "SQL"}


def test_extract_skills_maps_lowercase_ascii_tokens_in_required_skills() -> None:
    catalog = [
        {"name": "Go", "aliases": ["Golang"]},
        {"name": "JavaScript", "aliases": ["JS"]},
        {"name": "PostgreSQL", "aliases": ["Postgres"]},
    ]
    skills = extract_skills(required_skills="go, js, postgres", description="", catalog=catalog)

    assert set(skills) == {"Go", "JavaScript", "PostgreSQL"}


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


def test_extract_min_experience_and_job_level_from_text() -> None:
    assert extract_min_experience("Java Dev", "Yêu cầu 2+ năm kinh nghiệm làm việc") == 2.0
    assert extract_min_experience("Backend", "2-4 năm kinh nghiệm Spring Boot") == 2.0
    assert extract_min_experience("Intern", "Không yêu cầu kinh nghiệm, sẽ được đào tạo") == 0.0
    assert extract_min_experience("Fresher", "Có 6 tháng kinh nghiệm thực tập") == 0.5
    assert extract_min_experience("Engineer", "3.5 years of experience in Python") == 3.5

    assert extract_job_level("Tech Lead Java", "Phát triển hệ thống") == "LEAD"
    assert extract_job_level("Senior Backend Engineer", "Mô tả") == "SENIOR"
    assert extract_job_level("Mid-level QA", "Mô tả") == "MID"
    assert extract_job_level("Fresher / Junior Java", "Mô tả") == "JUNIOR"
    assert extract_job_level("Thực tập sinh Java", "Mô tả") == "INTERN"
    # Động từ "lead to" trong mô tả không được nhận nhầm là LEAD
    assert extract_job_level("Backend Developer", "This role will lead to great impact") is None


def test_merge_skills_deduplicates_variants_and_case() -> None:
    merged = merge_skills(["Java", "Spring Boot"], ["java", "SpringBoot", "Docker"], CATALOG)
    assert merged == ["Java", "Spring Boot", "Docker"]


def test_analyze_backfills_min_experience_and_job_level_when_omitted(fake_embedder: FakeEmbedder) -> None:
    response = client.post(
        PATH,
        json={
            "job_id": 456,
            "title": "Senior Java Developer",
            "description": "Yêu cầu tối thiểu 3 năm kinh nghiệm SpringBoot.",
            "required_skills": "Java",
            "skills": ["java", "SpringBoot"],
            "skill_catalog": CATALOG,
        },
    )

    assert response.status_code == 200
    body = response.json()
    assert body["min_experience"] == 3.0
    assert body["job_level"] == "SENIOR"
    assert body["skills"] == ["Java", "Spring Boot"]
    assert "Cap bac: SENIOR" in fake_embedder.texts[0]
    assert "Kinh nghiem toi thieu: 3.0 nam" in fake_embedder.texts[0]


def test_analyze_accepts_null_required_skills(fake_embedder: FakeEmbedder) -> None:
    response = client.post(
        PATH,
        json={
            "job_id": 789,
            "title": "Backend Developer",
            "description": "Phát triển API bằng Java và Spring Boot.",
            "required_skills": None,
            "skills": ["Java"],
            "skill_catalog": CATALOG,
        },
    )

    assert response.status_code == 200
    body = response.json()
    assert body["dimension"] == DIMENSION == 384
    assert len(body["vector"]) == DIMENSION
    assert "Java" in body["skills"]
    assert "Spring Boot" in body["skills"]
