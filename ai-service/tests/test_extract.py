import json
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


def _two_col_pdf_bytes(left_lines: list[str], right_lines: list[str]) -> bytes:
    document = pymupdf.open()
    page = document.new_page(width=595, height=842)
    for idx, line in enumerate(left_lines):
        page.insert_text((40, 60 + idx * 18), line, fontsize=10)
    for idx, line in enumerate(right_lines):
        page.insert_text((320, 60 + idx * 18), line, fontsize=10)
    return document.tobytes()


def _docx_bytes(text: str) -> bytes:
    document = Document()
    document.add_paragraph(text)
    buffer = BytesIO()
    document.save(buffer)
    return buffer.getvalue()


def _two_col_docx_bytes(left_lines: list[str], right_lines: list[str]) -> bytes:
    document = Document()
    table = document.add_table(rows=1, cols=2)
    left_cell = table.cell(0, 0)
    left_cell.text = left_lines[0]
    for line in left_lines[1:]:
        left_cell.add_paragraph(line)
    right_cell = table.cell(0, 1)
    right_cell.text = right_lines[0]
    for line in right_lines[1:]:
        right_cell.add_paragraph(line)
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


def test_extract_two_column_pdf_preserves_reading_order_and_structure() -> None:
    left = [
        "NGUYEN VAN A",
        "Backend Developer",
        "KY NANG",
        "Java, Spring Boot",
        "Postgres, Docker",
        "HOC VAN",
        "Dai hoc Bach khoa Ha Noi",
        "Ky su CNTT",
        "2017 - 2021",
    ]
    right = [
        "KINH NGHIEM LAM VIEC",
        "Backend Developer | Cong ty TNHH ABC",
        "03/2022 - Hien tai",
        "- Xay dung API Java va PostgreSQL",
        "- Toi uu truy van va gop du lieu",
        "Junior Java Developer | FPT Software",
        "06/2021 - 02/2022",
        "- Phat trien dich vu noi bo",
    ]
    catalog = [
        {"category_id": 1, "name": "Java", "aliases": ["Java SE"]},
        {"category_id": 2, "name": "Spring Boot", "aliases": ["SpringBoot"]},
        {"category_id": 3, "name": "PostgreSQL", "aliases": ["Postgres"]},
        {"category_id": 4, "name": "Docker", "aliases": []},
        {"category_id": 5, "name": "Go", "aliases": ["Golang"]},
    ]
    response = client.post(
        PATH,
        files={"file": ("cv_2col.pdf", _two_col_pdf_bytes(left, right), "application/pdf")},
        data={"skill_catalog": json.dumps(catalog)},
    )

    assert response.status_code == 200
    body = response.json()
    assert body["language"] == "en"
    assert body["desired_position"] == "Backend Developer"
    assert body["text"].index("Dai hoc Bach khoa Ha Noi") < body["text"].index("KINH NGHIEM LAM VIEC")

    skill_names = {s["name"]: s["category_id"] for s in body["skills"]}
    assert skill_names["Java"] == 1
    assert skill_names["Spring Boot"] == 2
    assert skill_names["PostgreSQL"] == 3
    assert skill_names["Docker"] == 4
    assert "Go" not in skill_names

    assert len(body["experiences"]) == 2
    assert body["experiences"][0]["title"] == "Backend Developer"
    assert body["experiences"][0]["company"] == "Cong ty TNHH ABC"
    assert body["experiences"][0]["start_date"] == "2022-03-01"
    assert body["experiences"][0]["end_date"] is None
    assert "PostgreSQL" in body["experiences"][0]["description"]

    assert len(body["educations"]) == 1
    assert "Bach khoa" in body["educations"][0]["school"]
    assert body["educations"][0]["start_date"] == "2017-01-01"
    assert body["educations"][0]["end_date"] == "2021-12-01"


def test_extract_docx_two_column_structured_vietnamese_cv() -> None:
    left = [
        "TRẦN THỊ B",
        "Vị trí mong muốn: Lập trình viên Fullstack",
        "Kỹ năng",
        "JS, ReactJS, Postgres, Git",
        "Học vấn",
        "Đại học Công nghệ - ĐHQGHN",
        "Cử nhân | Ngành: Khoa học máy tính",
        "09/2018 - 06/2022",
    ]
    right = [
        "Kinh nghiệm làm việc",
        "Fullstack Developer tại Công ty Cổ phần XYZ",
        "07/2022 - Hiện tại",
        "- Phát triển giao diện React và API NodeJS",
        "- Sửa lỗi và gỡ lỗi hệ thống",
    ]
    catalog = [
        {"category_id": 10, "name": "JavaScript", "aliases": ["JS"]},
        {"category_id": 11, "name": "React", "aliases": ["ReactJS"]},
        {"category_id": 12, "name": "PostgreSQL", "aliases": ["Postgres"]},
        {"category_id": 13, "name": "Go", "aliases": ["Golang"]},
    ]
    response = client.post(
        PATH,
        files={
            "file": (
                "cv.docx",
                _two_col_docx_bytes(left, right),
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            )
        },
        data={"skill_catalog": json.dumps(catalog)},
    )

    assert response.status_code == 200
    body = response.json()
    assert body["language"] == "vi"
    assert body["desired_position"] == "Lập trình viên Fullstack"
    skills = {s["name"]: s["category_id"] for s in body["skills"]}
    assert skills["JavaScript"] == 10
    assert skills["React"] == 11
    assert skills["PostgreSQL"] == 12
    assert skills["Git"] is None
    assert "Go" not in skills
    assert len(body["experiences"]) == 1
    assert body["experiences"][0]["company"] == "Công ty Cổ phần XYZ"
    assert body["experiences"][0]["end_date"] is None
    assert len(body["educations"]) == 1
    assert body["educations"][0]["degree"] == "Cử nhân"
    assert body["educations"][0]["major"] == "Khoa học máy tính"


@pytest.mark.parametrize(
    "foreign_text",
    [
        "履歴書 山田太郎 東京大学 ソフトウェアエンジニア 経験年数五年 スキル一覧",
        "Lebenslauf Max Mustermann Berufserfahrung Softwareentwickler Ausbildung Universitat Munchen Kenntnisse fur Backend Systeme mit Java und Docker",
    ],
)
def test_rejects_unsupported_language_with_msg03(foreign_text: str) -> None:
    response = client.post(
        PATH,
        files={
            "file": (
                "foreign.docx",
                _docx_bytes(foreign_text),
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            )
        },
    )

    assert response.status_code == 422
    detail = response.json()["detail"]
    assert detail["code"] == "CV_UNSUPPORTED_LANGUAGE"
    assert detail["message"] == "CV không thuộc tiếng Việt hoặc tiếng Anh nên chưa hỗ trợ trích xuất."


def _single_col_pdf_bytes(lines: list[str]) -> bytes:
    document = pymupdf.open()
    page = document.new_page(width=595, height=842)
    for idx, line in enumerate(lines):
        page.insert_text((45, 60 + idx * 18), line, fontsize=10)
    return document.tobytes()


def test_single_column_pdf_not_falsely_split_and_extracts_experience_and_education() -> None:
    lines = [
        "TRAN MINH DUC",
        "JAVA BACKEND DEVELOPER",
        "minhduc.dev@example.com | 0901234567 | TP. Ho Chi Minh",
        "MUC TIEU NGHE NGHIEP",
        "Java Backend Developer voi 3 nam kinh nghiem phat trien REST API bang Java Spring Boot va PostgreSQL.",
        "KINH NGHIEM LAM VIEC",
        "Backend Developer - Cong ty TNHH Phan mem An Phat 07/2024 - Nay",
        "- Phat trien REST API bang Java Spring Boot cho he thong thuong mai dien tu phuc vu 50000 nguoi dung.",
        "- Thiet ke schema va toi uu truy van SQL tren PostgreSQL giam 40% thoi gian truy van.",
        "Junior Java Developer - Cong ty CP Cong nghe Sao Viet 01/2023 - 06/2024",
        "- Xay dung module quan ly don hang bang Java va PostgreSQL.",
        "HOC VAN",
        "Cu nhan Cong nghe Thong tin 2018 - 2022",
        "Truong Dai hoc Khoa hoc Tu nhien (HCMUS) GPA: 3.2/4",
    ]
    response = client.post(
        PATH,
        files={"file": ("single_col.pdf", _single_col_pdf_bytes(lines), "application/pdf")},
    )

    assert response.status_code == 200
    body = response.json()
    assert len(body["experiences"]) == 2
    assert body["experiences"][0]["title"] == "Backend Developer"
    assert body["experiences"][0]["company"] == "Cong ty TNHH Phan mem An Phat"
    assert body["experiences"][0]["start_date"] == "2024-07-01"
    assert body["experiences"][0]["end_date"] is None
    assert body["experiences"][1]["title"] == "Junior Java Developer"
    assert body["experiences"][1]["company"] == "Cong ty CP Cong nghe Sao Viet"

    assert len(body["educations"]) == 1
    assert body["educations"][0]["school"] == "Truong Dai hoc Khoa hoc Tu nhien (HCMUS)"
    assert body["educations"][0]["degree"] == "Cử nhân"
    assert body["educations"][0]["major"] == "Cong nghe Thong tin"
    assert body["educations"][0]["start_date"] == "2018-01-01"
    assert body["educations"][0]["end_date"] == "2022-12-01"


def test_topcv_multiline_date_company_then_title_distinguishes_company_and_title() -> None:
    text = "\n".join(
        [
            "Nam Đặng Phương",
            "Kỹ sư phần mềm",
            "HỌC VẤN",
            "2016 - 2019 Đại học TopCV",
            "Khoa Công Nghệ Thông Tin",
            "KINH NGHIỆM LÀM VIỆC",
            "01/2022 - 3/2024 Công ty TopCV",
            "Kỹ sư phần mềm",
            "• Tư vấn giải pháp cho khách hàng doanh nghiệp.",
            "06/2019 - 1/2020 Công ty BCD TopCV",
            "Thực tập sinh Kỹ sư phần mềm",
            "• Hỗ trợ kiểm thử và bảo trì phần mềm.",
        ]
    )
    response = client.post(
        PATH,
        files={
            "file": (
                "topcv.docx",
                _docx_bytes(text),
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            )
        },
    )

    assert response.status_code == 200
    body = response.json()
    assert len(body["experiences"]) == 2
    assert body["experiences"][0]["title"] == "Kỹ sư phần mềm"
    assert body["experiences"][0]["company"] == "Công ty TopCV"
    assert body["experiences"][0]["start_date"] == "2022-01-01"
    assert body["experiences"][0]["end_date"] == "2024-03-01"
    assert body["experiences"][1]["title"] == "Thực tập sinh Kỹ sư phần mềm"
    assert body["experiences"][1]["company"] == "Công ty BCD TopCV"
    assert body["experiences"][1]["start_date"] == "2019-06-01"
    assert body["experiences"][1]["end_date"] == "2020-01-01"
