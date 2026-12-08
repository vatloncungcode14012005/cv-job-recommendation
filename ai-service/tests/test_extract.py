from io import BytesIO

import pymupdf
import pytest
from docx import Document
from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)

PATH = "/internal/v1/cv-analysis/extract"


def _pdf_bytes(text: str) -> bytes:
    document = pymupdf.open()
    page = document.new_page()
    page.insert_text((72, 72), text)
    return document.tobytes()


def _docx_bytes(text: str) -> bytes:
    document = Document()
    document.add_paragraph(text)
    buffer = BytesIO()
    document.save(buffer)
    return buffer.getvalue()


def test_extract_pdf_returns_text() -> None:
    response = client.post(
        PATH,
        files={"file": ("cv.pdf", _pdf_bytes("Nguyen Van A - Backend Developer"), "application/pdf")},
    )

    assert response.status_code == 200
    body = response.json()
    assert "Backend Developer" in body["text"]
    assert body["page_count"] == 1


def test_extract_docx_returns_text() -> None:
    response = client.post(
        PATH,
        files={"file": ("cv.docx", _docx_bytes("Tran Thi B - Ke toan"), "application/vnd.openxmlformats-officedocument.wordprocessingml.document")},
    )

    assert response.status_code == 200
    assert "Ke toan" in response.json()["text"]


def test_rejects_unsupported_file_type() -> None:
    response = client.post(
        PATH,
        files={"file": ("cv.txt", b"noi dung", "text/plain")},
    )

    assert response.status_code == 415
    assert response.json()["detail"]["code"] == "CV_INVALID_FILE_TYPE"


def test_empty_text_returns_422() -> None:
    response = client.post(
        PATH,
        files={"file": ("scan.pdf", _pdf_bytes(""), "application/pdf")},
    )

    assert response.status_code == 422
    assert response.json()["detail"]["code"] == "CV_EXTRACT_EMPTY"


def test_rejects_oversized_file() -> None:
    response = client.post(
        PATH,
        files={"file": ("cv.pdf", b"%PDF-" + b"x" * (5 * 1024 * 1024), "application/pdf")},
    )

    assert response.status_code == 413
    assert response.json()["detail"]["code"] == "CV_FILE_TOO_LARGE"


def test_requires_service_token_when_configured(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("SERVICE_TOKEN", "secret")
    payload = _pdf_bytes("Nguyen Van A")

    missing = client.post(PATH, files={"file": ("cv.pdf", payload, "application/pdf")})
    wrong = client.post(
        PATH,
        files={"file": ("cv.pdf", payload, "application/pdf")},
        headers={"X-Service-Token": "khac"},
    )
    ok = client.post(
        PATH,
        files={"file": ("cv.pdf", payload, "application/pdf")},
        headers={"X-Service-Token": "secret"},
    )

    assert missing.status_code == 401
    assert wrong.status_code == 401
    assert ok.status_code == 200
