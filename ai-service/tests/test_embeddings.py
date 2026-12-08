import pytest
from fastapi.testclient import TestClient

from app.embeddings import DIMENSION, MODEL_NAME, ModelUnavailableError, get_embedder
from app.main import app

client = TestClient(app)

PATH = "/internal/v1/embeddings/profile"


class FakeEmbedder:
    """Tránh tải model thật (vài trăm MB) khi chạy test."""

    def __init__(self, error: Exception | None = None) -> None:
        self.error = error
        self.texts: list[str] = []

    def encode(self, text: str) -> list[float]:
        self.texts.append(text)
        if self.error is not None:
            raise self.error
        return [0.01] * DIMENSION


@pytest.fixture()
def fake_embedder():
    embedder = FakeEmbedder()
    app.dependency_overrides[get_embedder] = lambda: embedder
    yield embedder
    app.dependency_overrides.clear()


def test_returns_384_dimension_vector(fake_embedder: FakeEmbedder) -> None:
    response = client.post(PATH, json={"text": "Ky nang: Java, Spring Boot, PostgreSQL"})

    assert response.status_code == 200
    body = response.json()
    assert body["model"] == MODEL_NAME
    assert body["dimension"] == DIMENSION == 384
    assert len(body["vector"]) == DIMENSION
    assert all(isinstance(value, float) for value in body["vector"])
    assert fake_embedder.texts == ["Ky nang: Java, Spring Boot, PostgreSQL"]


def test_trims_text_before_embedding(fake_embedder: FakeEmbedder) -> None:
    response = client.post(PATH, json={"text": "  Ho so ung vien  "})

    assert response.status_code == 200
    assert fake_embedder.texts == ["Ho so ung vien"]


@pytest.mark.parametrize("payload", [{"text": ""}, {"text": "   "}, {}])
def test_empty_text_returns_422(fake_embedder: FakeEmbedder, payload: dict) -> None:
    response = client.post(PATH, json=payload)

    assert response.status_code == 422
    assert response.json()["detail"]["code"] == "AI_TEXT_EMPTY"
    assert fake_embedder.texts == []


def test_model_unavailable_returns_503() -> None:
    app.dependency_overrides[get_embedder] = lambda: FakeEmbedder(ModelUnavailableError("loi"))
    try:
        response = client.post(PATH, json={"text": "Ky nang: Java"})
    finally:
        app.dependency_overrides.clear()

    assert response.status_code == 503
    assert response.json()["detail"]["code"] == "AI_MODEL_UNAVAILABLE"


def test_requires_service_token_when_configured(monkeypatch: pytest.MonkeyPatch, fake_embedder: FakeEmbedder) -> None:
    monkeypatch.setenv("SERVICE_TOKEN", "secret")

    missing = client.post(PATH, json={"text": "Ky nang: Java"})
    wrong = client.post(PATH, json={"text": "Ky nang: Java"}, headers={"X-Service-Token": "khac"})
    ok = client.post(PATH, json={"text": "Ky nang: Java"}, headers={"X-Service-Token": "secret"})

    assert missing.status_code == 401
    assert wrong.status_code == 401
    assert missing.json()["detail"]["code"] == "AI_UNAUTHORIZED"
    assert ok.status_code == 200
    assert len(ok.json()["vector"]) == DIMENSION
