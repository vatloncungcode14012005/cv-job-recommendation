"""Trích xuất văn bản và thông tin có cấu trúc từ CV PDF/DOCX (FR-07, UC-07, M42–M43).

Hỗ trợ:
- Đọc PDF qua ``pdfplumber`` (ưu tiên tách đúng thứ tự đọc cho bố cục 2 cột) kèm fallback
  sang ``pymupdf`` khi tệp đặc biệt/thiếu text.
- Đọc DOCX qua ``python-docx`` theo đúng thứ tự đoạn văn và bảng (xử lý bảng 2 cột).
- Kiểm tra ngôn ngữ (chỉ nhận tiếng Việt hoặc tiếng Anh; các ngôn ngữ khác trả
  ``"unsupported"`` để API báo lỗi riêng phục vụ MSG-03).
- Trích xuất có cấu trúc: ``desired_position``, ``skills`` (kèm ``category_id`` từ từ điển),
  ``experiences``, ``educations``.
"""

from __future__ import annotations

import re
import unicodedata
from datetime import date
from io import BytesIO
from typing import Any

import pdfplumber
import pymupdf
from docx import Document
from docx.oxml.table import CT_Tbl
from docx.oxml.text.paragraph import CT_P
from docx.table import Table
from docx.text.paragraph import Paragraph

from app.job_analysis import _catalog_entries, _contains_needle, _has_non_ascii, normalize

_VI_SPECIAL_CHARS = set("ăâđêôơưĂÂĐÊÔƠƯ")
_VI_TONE_CHARS = set(
    "àáảãạằắẳẵặầấẩẫậèéẻẽẹềếểễệìíỉĩịòóỏõọồốổỗộờớởỡợùúủũụừứửữựỳýỷỹỵ"
    "ÀÁẢÃẠẰẮẲẴẶẦẤẨẪẬÈÉẺẼẸỀẾỂỄỆÌÍỈĨỊÒÓỎÕỌỒỐỔỖỘỜỚỞỠỢÙÚỦŨỤỪỨỬỮỰỲÝỶỸỴ"
)
_OTHER_EUROPEAN_CHARS = set("ßäöüñç¿¡ÄÖÜÑÇ")
_OTHER_EUROPEAN_STOPWORDS = {
    "lebenslauf",
    "berufserfahrung",
    "ausbildung",
    "kenntnisse",
    "fahigkeiten",
    "sprachen",
    "experience",
    "formation",
    "competences",
    "experiencia",
    "educacion",
    "habilidades",
    "und",
    "mit",
    "fur",
    "uber",
    "der",
    "die",
    "das",
    "ein",
    "eine",
    "pour",
    "avec",
    "dans",
    "les",
    "des",
    "une",
    "sur",
    "chez",
    "para",
    "los",
    "las",
    "del",
    "con",
    "por",
}
_EN_VI_HINTS = {
    "experience",
    "education",
    "skills",
    "summary",
    "projects",
    "developer",
    "engineer",
    "university",
    "college",
    "the",
    "and",
    "for",
    "with",
    "from",
    "work",
    "present",
    "kinh",
    "nghiem",
    "hoc",
    "van",
    "ky",
    "nang",
    "cong",
    "ty",
    "vi",
    "tri",
    "nguyen",
    "tran",
    "le",
    "pham",
    "hoang",
    "ha",
    "noi",
    "ho",
    "chi",
    "minh",
}

_SECTION_KEYWORDS: dict[str, tuple[str, ...]] = {
    "summary": (
        "muc tieu nghe nghiep",
        "muc tieu",
        "gioi thieu ban than",
        "gioi thieu",
        "tom tat",
        "summary",
        "career objective",
        "objective",
        "profile",
        "about me",
    ),
    "skills": (
        "ky nang chuyen mon",
        "ky nang",
        "cong nghe",
        "chuyen mon",
        "technical skills",
        "core competencies",
        "tech stack",
        "skills",
    ),
    "experience": (
        "kinh nghiem lam viec",
        "lich su lam viec",
        "qua trinh lam viec",
        "kinh nghiem thuc tap",
        "kinh nghiem",
        "professional experience",
        "work experience",
        "working experience",
        "work history",
        "employment history",
        "internship experience",
        "relevant experience",
        "experiences",
        "experience",
    ),
    "education": (
        "trinh do hoc van",
        "qua trinh hoc tap",
        "hoc van & bang cap",
        "hoc van va bang cap",
        "hoc van",
        "dao tao",
        "academic background",
        "education & training",
        "education and training",
        "education",
    ),
    "projects": (
        "du an tham gia",
        "du an ca nhan",
        "du an thuc te",
        "du an tieu bieu",
        "du an",
        "projects",
        "personal projects",
    ),
    "other": (
        "chung chi",
        "giai thuong",
        "danh hieu va giai thuong",
        "hoat dong",
        "hoat dong & chung chi",
        "hoat dong va chung chi",
        "hoat dong ngoai khoa",
        "nguoi tham chieu",
        "nguoi gioi thieu",
        "lien he",
        "so thich",
        "ngoai ngu",
        "thong tin ca nhan",
        "certifications",
        "certificates",
        "awards",
        "activities",
        "references",
        "contact",
        "interests",
        "languages",
        "personal information",
    ),
}

_POSITION_LABELS = (
    "vi tri ung tuyen",
    "vi tri mong muon",
    "vi tri cong viec",
    "chuc danh",
    "desired position",
    "job title",
    "position",
    "title",
    "role",
)

_ROLE_KEYWORDS = (
    "developer",
    "engineer",
    "manager",
    "analyst",
    "designer",
    "tester",
    "qa",
    "intern",
    "fresher",
    "lead",
    "architect",
    "specialist",
    "accountant",
    "marketer",
    "consultant",
    "lap trinh",
    "ky su",
    "chuyen vien",
    "nhan vien",
    "ke toan",
    "quan ly",
    "thiet ke",
    "phan tich",
    "kiem thu",
    "thuc tap",
)

_SKILL_GROUP_PREFIXES = (
    "languages",
    "programming languages",
    "ngon ngu lap trinh",
    "ngon ngu",
    "frameworks",
    "framework",
    "libraries",
    "backend",
    "frontend",
    "fullstack",
    "database",
    "databases",
    "co so du lieu",
    "tools",
    "devops",
    "cloud",
    "ky nang mem",
    "soft skills",
    "ky nang chuyen mon",
    "technical skills",
    "others",
    "khac",
)

_COMPANY_HINTS = (
    "cong ty",
    "cty",
    "tnhh",
    "cp",
    "jsc",
    "co.",
    "ltd",
    "inc",
    "corp",
    "corporation",
    "group",
    "bank",
    "software",
    "tech",
    "technology",
    "technologies",
    "solutions",
    "lab",
    "labs",
    "studio",
    "systems",
    "fpt",
    "viettel",
    "vng",
    "vnpt",
    "tiki",
    "shopee",
    "grab",
    "momo",
    "vnpay",
    "nashtech",
    "kms",
)

_SCHOOL_HINTS = (
    "dai hoc",
    "dh ",
    "hoc vien",
    "cao dang",
    "cd ",
    "truong",
    "university",
    "college",
    "institute",
    "academy",
    "polytechnic",
    "rmit",
    "hust",
    "vnu",
    "uit",
    "ptit",
    "neu",
    "ftu",
    "ueh",
)

_DEGREE_HINTS: tuple[tuple[str, str], ...] = (
    ("tien si", "Tiến sĩ"),
    ("phd", "PhD"),
    ("thac si", "Thạc sĩ"),
    ("master", "Master"),
    ("msc", "MSc"),
    ("mba", "MBA"),
    ("ky su", "Kỹ sư"),
    ("cu nhan", "Cử nhân"),
    ("bachelor", "Bachelor"),
    ("engineer", "Engineer"),
    ("bsc", "BSc"),
    ("cao dang", "Cao đẳng"),
)

_MONTH_MAP = {
    "jan": 1,
    "january": 1,
    "feb": 2,
    "february": 2,
    "mar": 3,
    "march": 3,
    "apr": 4,
    "april": 4,
    "may": 5,
    "jun": 6,
    "june": 6,
    "jul": 7,
    "july": 7,
    "aug": 8,
    "august": 8,
    "sep": 9,
    "sept": 9,
    "september": 9,
    "oct": 10,
    "october": 10,
    "nov": 11,
    "november": 11,
    "dec": 12,
    "december": 12,
}

_PRESENT_PATTERN = r"(?:present|current|now|hien\s*tai|hien\s*nay|nay|den\s*nay)"
_DATE_TOKEN_PATTERN = (
    r"(?:"
    r"(?:0?[1-9]|1[0-2])[./-](?:19|20)\d{2}"
    r"|(?:19|20)\d{2}[-/.](?:0?[1-9]|1[0-2])"
    r"|(?:thang\s*|t)(?:0?[1-9]|1[0-2])[-/.](?:19|20)\d{2}"
    r"|(?:jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\.?,?\s*(?:19|20)\d{2}"
    r"|(?:19|20)\d{2}"
    r")"
)
_DATE_RANGE_RE = re.compile(
    rf"(?P<start>{_DATE_TOKEN_PATTERN})\s*(?:-|–|—|~|\bto\b|\bden\b)\s*(?P<end>{_PRESENT_PATTERN}|{_DATE_TOKEN_PATTERN})",
    flags=re.IGNORECASE,
)


def _group_words_into_lines(words: list[dict[str, Any]], y_tolerance: float = 4.0) -> list[list[dict[str, Any]]]:
    """Gom các từ cùng dòng theo toạ độ dọc ``top``."""
    sorted_words = sorted(words, key=lambda w: (float(w["top"]), float(w["x0"])))
    lines: list[list[dict[str, Any]]] = []
    for word in sorted_words:
        if not lines or abs(float(word["top"]) - float(lines[-1][0]["top"])) > y_tolerance:
            lines.append([word])
        else:
            lines[-1].append(word)
    return lines


def _find_two_column_split(words: list[dict[str, Any]], width: float) -> float | None:
    """Tìm rãnh trắng dọc thực sự giữa 2 cột trong trang PDF.

    Khác với cách đếm tỷ lệ từ cắt ngang 1 đường thẳng (vốn luôn <15% kể cả ở trang 1 cột),
    thuật toán này gom từ theo dòng và đòi hỏi phải có rãnh trống đủ rộng (>= 12pt) tách
    biệt rõ cột trái và cột phải trên nhiều dòng song song, đồng thời rất ít dòng cắt qua rãnh.
    """
    if len(words) < 10 or width <= 0:
        return None
    lines = _group_words_into_lines(words)
    if len(lines) < 5:
        return None

    left_bound = width * 0.28
    right_bound = width * 0.72
    half_gutter = 6.0
    max_crossing_lines = max(2, int(len(lines) * 0.12))

    best_split: float | None = None
    best_score = -1.0
    step = max(width / 60.0, 5.0)
    candidate = left_bound
    while candidate <= right_bound:
        left_edge = candidate - half_gutter
        right_edge = candidate + half_gutter

        crossing_lines = 0
        both_sides_clean = 0
        for line in lines:
            has_left = False
            has_right = False
            crosses_gutter = False
            for w in line:
                x0 = float(w["x0"])
                x1 = float(w["x1"])
                if x1 <= left_edge:
                    has_left = True
                elif x0 >= right_edge:
                    has_right = True
                else:
                    crosses_gutter = True
                    break
            if crosses_gutter:
                crossing_lines += 1
            elif has_left and has_right:
                both_sides_clean += 1

        if (
            both_sides_clean >= 4
            and crossing_lines <= max_crossing_lines
            and crossing_lines < both_sides_clean
        ):
            left_words = [w for w in words if float(w["x1"]) <= left_edge]
            right_words = [w for w in words if float(w["x0"]) >= right_edge]
            if len(left_words) >= 5 and len(right_words) >= 5:
                left_top = min(float(w["top"]) for w in left_words)
                left_bottom = max(float(w["bottom"]) for w in left_words)
                right_top = min(float(w["top"]) for w in right_words)
                right_bottom = max(float(w["bottom"]) for w in right_words)
                overlap = min(left_bottom, right_bottom) - max(left_top, right_top)
                if overlap > 20.0:
                    score = (
                        both_sides_clean * 10.0
                        + min(len(left_words), len(right_words)) * 0.2
                        - crossing_lines * 25.0
                    )
                    if score > best_score:
                        best_score = score
                        best_split = candidate
        candidate += step
    return best_split


def extract_pdf_text(data: bytes) -> tuple[str, int]:
    """Đọc văn bản PDF bằng ``pdfplumber`` (hỗ trợ 2 cột), fallback sang ``pymupdf`` nếu cần."""
    pages_text: list[str] = []
    page_count = 0
    try:
        with pdfplumber.open(BytesIO(data)) as pdf:
            page_count = len(pdf.pages)
            for page in pdf.pages:
                words = page.extract_words(keep_blank_chars=False, use_text_flow=False) or []
                split_x = _find_two_column_split(words, float(page.width or 0))
                if split_x is not None:
                    left_crop = page.crop((0, 0, split_x, page.height))
                    right_crop = page.crop((split_x, 0, page.width, page.height))
                    left_text = (left_crop.extract_text(x_tolerance=2, y_tolerance=3) or "").strip()
                    right_text = (right_crop.extract_text(x_tolerance=2, y_tolerance=3) or "").strip()
                    combined = "\n".join(part for part in (left_text, right_text) if part)
                else:
                    combined = (page.extract_text(layout=False, x_tolerance=2, y_tolerance=3) or "").strip()
                if combined:
                    pages_text.append(combined)
    except Exception:
        pages_text = []

    text = "\n".join(pages_text).strip()
    if len(text) >= 10:
        return text, max(page_count, 1)

    with pymupdf.open(stream=data, filetype="pdf") as document:
        fallback_text = "\n".join(page.get_text() for page in document).strip()
        if len(fallback_text) > len(text):
            text = fallback_text
        page_count = document.page_count
    return text, page_count


def _extract_table_lines(table: Table) -> list[str]:
    """Đọc bảng DOCX; nếu là bố cục 2 cột thì đọc hết cột trái rồi sang cột phải."""
    if len(table.columns) == 2 and 1 <= len(table.rows) <= 3:
        is_two_col_layout = any(
            len(row.cells) == 2 and (len(cell.paragraphs) > 1 or "\n" in cell.text)
            for row in table.rows
            for cell in row.cells
        )
        if is_two_col_layout:
            left_lines: list[str] = []
            right_lines: list[str] = []
            seen_tcs: set[int] = set()
            for row in table.rows:
                for idx, cell in enumerate(row.cells):
                    tc_id = id(cell._tc)
                    if tc_id in seen_tcs:
                        continue
                    seen_tcs.add(tc_id)
                    target = left_lines if idx == 0 else right_lines
                    for p in cell.paragraphs:
                        val = p.text.strip()
                        if val:
                            target.append(val)
            return left_lines + right_lines

    lines: list[str] = []
    for row in table.rows:
        seen_tcs: set[int] = set()
        cells: list[str] = []
        for cell in row.cells:
            tc_id = id(cell._tc)
            if tc_id in seen_tcs:
                continue
            seen_tcs.add(tc_id)
            val = cell.text.strip()
            if val:
                cells.append(val)
        if cells:
            lines.append(" | ".join(cells))
    return lines


def extract_docx_text(data: bytes) -> tuple[str, int]:
    """Đọc DOCX theo đúng thứ tự đoạn văn và bảng."""
    document = Document(BytesIO(data))
    lines: list[str] = []
    for child in document.element.body.iterchildren():
        if isinstance(child, CT_P):
            text = Paragraph(child, document).text.strip()
            if text:
                lines.append(text)
        elif isinstance(child, CT_Tbl):
            lines.extend(_extract_table_lines(Table(child, document)))
    return "\n".join(lines), 1


def _is_non_latin_letter(ch: str) -> bool:
    code = ord(ch)
    return (
        0x4E00 <= code <= 0x9FFF  # CJK Unified
        or 0x3400 <= code <= 0x4DBF  # CJK Extension A
        or 0x3040 <= code <= 0x309F  # Hiragana
        or 0x30A0 <= code <= 0x30FF  # Katakana
        or 0xAC00 <= code <= 0xD7AF  # Hangul
        or 0x0400 <= code <= 0x04FF  # Cyrillic
        or 0x0600 <= code <= 0x06FF  # Arabic
        or 0x0590 <= code <= 0x05FF  # Hebrew
        or 0x0E00 <= code <= 0x0E7F  # Thai
        or 0x0900 <= code <= 0x097F  # Devanagari
        or 0x0370 <= code <= 0x03FF  # Greek
    )


def detect_cv_language(text: str) -> str:
    """Phát hiện ngôn ngữ CV: trả ``'vi'``, ``'en'`` hoặc ``'unsupported'`` (UC-06 E3)."""
    if not text or not text.strip():
        return "en"

    letters = [ch for ch in text if ch.isalpha()]
    non_latin = sum(1 for ch in letters if _is_non_latin_letter(ch))
    if non_latin >= 10 and letters and (non_latin / len(letters)) > 0.25:
        return "unsupported"

    vi_hits = [ch for ch in text if ch in _VI_SPECIAL_CHARS or ch in _VI_TONE_CHARS]
    if len(set(vi_hits)) >= 2 or len(vi_hits) >= 3:
        return "vi"

    words = re.findall(r"[A-Za-zÀ-ÖØ-öø-ÿß]+", text)
    if len(words) >= 8:
        euro_char_count = sum(1 for ch in text if ch in _OTHER_EUROPEAN_CHARS)
        norm_words = [normalize(w) for w in words]
        euro_stop_count = sum(1 for w in norm_words if w in _OTHER_EUROPEAN_STOPWORDS)
        en_vi_count = sum(1 for w in norm_words if w in _EN_VI_HINTS)
        if (euro_char_count >= 2 or euro_stop_count >= 3) and (euro_char_count + euro_stop_count) > en_vi_count:
            return "unsupported"

    return "en"


def _match_section_header(line: str) -> tuple[str, str] | None:
    """Kiểm tra dòng có phải tiêu đề mục CV không; trả ``(section_name, inline_content)``."""
    stripped = line.strip()
    if not stripped or len(stripped) > 120:
        return None
    if ":" in stripped:
        head_part, rest = stripped.split(":", 1)
    else:
        head_part, rest = stripped, ""

    # Bỏ ký tự icon/PUA của mẫu TopCV/Canva và số mục đầu dòng.
    cleaned = re.sub(r"^[^\wÀ-ỹ]+", "", head_part.strip())
    cleaned = re.sub(r"^(?:[IVXLC]+|\d+)\s*[.)]\s*", "", cleaned, flags=re.IGNORECASE)
    cleaned = cleaned.strip(" -•*▪►:：|")
    norm = normalize(cleaned)
    if not norm or len(norm) > 50:
        return None

    for section, keywords in _SECTION_KEYWORDS.items():
        if norm in keywords:
            return section, rest.strip()
    return None


def _split_sections(text: str) -> dict[str, list[str]]:
    sections: dict[str, list[str]] = {
        "header": [],
        "summary": [],
        "skills": [],
        "experience": [],
        "education": [],
        "projects": [],
        "other": [],
    }
    current = "header"
    for raw_line in text.splitlines():
        line = raw_line.strip()
        if not line:
            continue
        matched = _match_section_header(line)
        if matched is not None:
            current, inline = matched
            if inline:
                sections[current].append(inline)
            continue
        sections[current].append(line)
    return sections


def _looks_like_contact_or_meta(line: str) -> bool:
    low = line.lower()
    if "@" in line or "http://" in low or "https://" in low or "linkedin.com" in low or "github.com" in low:
        return True
    digits = sum(1 for ch in line if ch.isdigit())
    if digits >= 7:
        return True
    return False


def _extract_desired_position(sections: dict[str, list[str]]) -> str | None:
    top_lines = sections["header"] + sections["summary"]
    for line in top_lines:
        if ":" in line:
            label, value = line.split(":", 1)
            if normalize(label) in _POSITION_LABELS:
                cleaned = value.strip(" -|•")
                if cleaned:
                    return cleaned[:150]

    for line in sections["header"]:
        if _looks_like_contact_or_meta(line):
            continue
        parts = re.split(r"\s+[-–|]\s+", line) if re.search(r"\s+[-–|]\s+", line) else [line]
        for part in parts:
            candidate = part.strip(" •*-")
            if not candidate or len(candidate) > 100 or _looks_like_contact_or_meta(candidate):
                continue
            norm = normalize(candidate)
            if any(re.search(r"(?<![a-z])" + re.escape(kw) + r"(?![a-z])", norm) for kw in _ROLE_KEYWORDS):
                return candidate[:150]
    return None


def _build_catalog_maps(
    skill_catalog: list[dict[str, Any]] | None,
) -> tuple[list[tuple[str, str]], dict[str, tuple[str, bool]], dict[str, int | None]]:
    entries, lookup = _catalog_entries(skill_catalog or [])
    id_by_canonical: dict[str, int | None] = {}
    for item in skill_catalog or []:
        if isinstance(item, dict):
            name = (item.get("name") or "").strip()
            cat_id = item.get("category_id")
        else:
            name = (getattr(item, "name", "") or "").strip()
            cat_id = getattr(item, "category_id", None)
        if name:
            id_by_canonical.setdefault(normalize(name), int(cat_id) if cat_id is not None else None)
    return entries, lookup, id_by_canonical


def _split_skill_tokens(line: str) -> list[str]:
    """Tách danh sách kỹ năng theo dấu phẩy/chấm phẩy nhưng **không** tách bên trong ngoặc.

    Trước đây tách thẳng theo dấu phẩy nên "UML (Use Case Diagram, Activity Diagram)" bị cắt
    thành nhiều mảnh rác như "Activity Diagram" hay "Sequence".
    """
    tokens: list[str] = []
    current: list[str] = []
    depth = 0
    for char in line:
        if char == "(":
            depth += 1
        elif char == ")":
            depth = max(0, depth - 1)
        if char in ",;/|" and depth == 0:
            tokens.append("".join(current))
            current = []
            continue
        current.append(char)
    tokens.append("".join(current))
    return tokens


_SKILL_NAME_PREFIXES = (
    "thành thạo ", "thông thạo ", "sử dụng ", "biết ", "có ", "kinh nghiệm ",
    "làm việc với ", "hiểu ", "nắm vững ", "cơ bản về ",
)

_NEGATION_HEADS = ("không", "chưa", "chẳng")


def _strip_skill_prefix(token: str) -> str:
    """Bỏ cụm dẫn như "Thành thạo ", "Biết " đứng trước tên kỹ năng."""
    cleaned = token.strip()
    changed = True
    while changed:
        changed = False
        low = cleaned.lower()
        for prefix in _SKILL_NAME_PREFIXES:
            if low.startswith(prefix) and len(cleaned) > len(prefix) + 1:
                cleaned = cleaned[len(prefix):].strip()
                changed = True
                break
    return cleaned


def _looks_like_skill_token(token: str) -> bool:
    """Lọc tên kỹ năng tự do trước khi lưu: bỏ ngày tháng, mảnh câu, chữ thường đầu dòng."""
    cleaned = token.strip()
    if not cleaned or len(cleaned) > 40:
        return False
    if not re.search(r"[A-Za-zÀ-ỹ]", cleaned):
        return False
    if any(char.isdigit() for char in cleaned):
        return False
    if cleaned.count("(") != cleaned.count(")"):
        return False
    if len(cleaned.split()) > 4:
        return False
    if re.search(r"[.!?]$", cleaned):
        return False
    if cleaned.split()[0].lower() in _NEGATION_HEADS:
        return False
    # "DỰ ÁN THỰC TẾ", "CHỨNG CHỈ GIẢI THƯỞNG" là tên mục, không phải kỹ năng.
    if cleaned.isupper() and len(cleaned.split()) >= 2:
        return False
    # Tên kỹ năng thực tế bắt đầu bằng chữ hoa (Git, React, SRS); mảnh câu sót lại
    # thường bắt đầu bằng chữ thường ("workshop", "tion Handling").
    return cleaned[0].isupper() or cleaned[0] in "#."


def _noi_tu_bi_ngat(text: str) -> str:
    """Nối từ bị ngắt bằng dấu gạch nối khi PDF xuống dòng ("Excep-\\ntion" -> "Exception")."""
    return re.sub(r"(?<=[A-Za-zÀ-ỹ])-\s*\n\s*(?=[a-zà-ỹ])", "", text)


def _extract_skills(
    full_text: str,
    skill_lines: list[str],
    skill_catalog: list[dict[str, Any]] | None,
) -> list[dict[str, Any]]:
    entries, lookup, id_by_canonical = _build_catalog_maps(skill_catalog)
    found: list[dict[str, Any]] = []
    seen: set[str] = set()

    def add_skill(name: str, category_id: int | None) -> None:
        cleaned = re.sub(r"\s+", " ", name).strip()[:100]
        key = normalize(cleaned)
        if not key or key in seen:
            return
        seen.add(key)
        found.append({"name": cleaned, "category_id": category_id})

    combined_raw = re.sub(r"\s+", " ", unicodedata.normalize("NFC", full_text)).strip()
    combined_norm = normalize(full_text)
    for needle, canonical in entries:
        if _contains_needle(combined_raw, combined_norm, needle):
            add_skill(canonical, id_by_canonical.get(normalize(canonical)))

    for raw_line in skill_lines:
        line = raw_line.strip(" -•*▪►\t")
        if not line:
            continue
        if ":" in line:
            prefix, rest = line.split(":", 1)
            if normalize(prefix) in _SKILL_GROUP_PREFIXES or len(prefix.strip()) <= 25:
                line = rest.strip()
        for token in _split_skill_tokens(line):
            token = token.strip(" .-•*▪►\t()")
            if not token:
                continue
            # "ERD và UML", "SQL hay Draw.io": tách theo liên từ tiếng Việt.
            pieces = re.split(r"\s+(?:và|hoặc|hay)\s+", token)
            if len(pieces) > 1:
                for piece in pieces:
                    piece = piece.strip(" .-•*▪►\t()")
                    if not piece:
                        continue
                    norm_piece = normalize(piece)
                    match_piece = lookup.get(norm_piece)
                    if match_piece is not None:
                        canonical_piece = match_piece[0]
                        add_skill(canonical_piece,
                                  id_by_canonical.get(normalize(canonical_piece)))
                    else:
                        cleaned_piece = _strip_skill_prefix(piece)
                        if _looks_like_skill_token(cleaned_piece):
                            add_skill(cleaned_piece, None)
                continue
            norm_token = normalize(token)
            match = lookup.get(norm_token)
            if match is not None:
                canonical, is_short_ascii = match
                if _has_non_ascii(token) and is_short_ascii:
                    add_skill(token, None)
                else:
                    add_skill(canonical, id_by_canonical.get(normalize(canonical)))
            else:
                cleaned_token = _strip_skill_prefix(token)
                if _looks_like_skill_token(cleaned_token):
                    add_skill(cleaned_token, None)

    return found


def _parse_single_date(token: str, is_end: bool = False) -> date | None:
    cleaned = normalize(token).strip(" .,")
    if not cleaned:
        return None
    if re.fullmatch(_PRESENT_PATTERN, cleaned):
        return None

    m = re.fullmatch(r"(?:thang\s*|t)?(\d{1,2})[-/.](\d{4})", cleaned)
    if m:
        month, year = int(m.group(1)), int(m.group(2))
        if 1 <= month <= 12 and 1950 <= year <= 2100:
            return date(year, month, 1)

    m = re.fullmatch(r"(\d{4})[-/.](\d{1,2})", cleaned)
    if m:
        year, month = int(m.group(1)), int(m.group(2))
        if 1 <= month <= 12 and 1950 <= year <= 2100:
            return date(year, month, 1)

    m = re.fullmatch(r"([a-z]+)[.,]?\s+(\d{4})", cleaned)
    if m and m.group(1) in _MONTH_MAP:
        year = int(m.group(2))
        if 1950 <= year <= 2100:
            return date(year, _MONTH_MAP[m.group(1)], 1)

    m = re.fullmatch(r"(\d{4})", cleaned)
    if m:
        year = int(m.group(1))
        if 1950 <= year <= 2100:
            return date(year, 12 if is_end else 1, 1)
    return None


_ACCENT_FOLD_TABLE = str.maketrans(
    "áàảãạăắằẳẵặâấầẩẫậđéèẻẽẹêếềểễệíìỉĩịóòỏõọôốồổỗộơớờởỡợúùủũụưứừửữựýỳỷỹỵ"
    "ÁÀẢÃẠĂẮẰẲẴẶÂẤẦẨẪẬĐÉÈẺẼẸÊẾỀỂỄỆÍÌỈĨỊÓÒỎÕỌÔỐỒỔỖỘƠỚỜỞỠỢÚÙỦŨỤƯỨỪỬỮỰÝỲỶỸỴ",
    "aaaaaaaaaaaaaaaaadeeeeeeeeeeeiiiiiooooooooooooooooouuuuuuuuuuuyyyyy"
    "AAAAAAAAAAAAAAAAADEEEEEEEEEEEIIIIIOOOOOOOOOOOOOOOOOUUUUUUUUUUUYYYYY",
)


def _fold_accents_1to1(text: str) -> str:
    """Bỏ dấu tiếng Việt giữ nguyên độ dài chuỗi (NFC) để giữ đúng vị trí cắt."""
    return unicodedata.normalize("NFC", text).translate(_ACCENT_FOLD_TABLE)


def _parse_date_range(line: str) -> tuple[date | None, date | None, str]:
    """Trích khoảng ngày đầu tiên trong dòng và trả về ``(start_date, end_date, remainder_text)``."""
    nfc_line = unicodedata.normalize("NFC", line)
    folded = _fold_accents_1to1(nfc_line)
    match = _DATE_RANGE_RE.search(folded)
    if not match:
        return None, None, line
    start_date = _parse_single_date(match.group("start"), is_end=False)
    if start_date is None:
        return None, None, line
    end_raw = match.group("end")
    end_is_present = re.fullmatch(_PRESENT_PATTERN, normalize(end_raw)) is not None
    end_date = None if end_is_present else _parse_single_date(end_raw, is_end=True)
    if end_date is not None and end_date < start_date:
        end_date = start_date
    left_rem = nfc_line[: match.start()].rstrip(" ([|,-–—:\t")
    right_rem = nfc_line[match.end() :].lstrip(" )]|,-–—:\t")
    # Nếu cặp ngoặc bao quanh toàn bộ khoảng ngày (VD: "(01/2025 – 05/2025)") thì bỏ gọn,
    # nhưng giữ nguyên ngoặc hợp lệ như "(UEH)" ở cuối phần còn lại.
    remainder = f"{left_rem} {right_rem}".strip(" |,-–—:\t")
    if remainder.startswith("(") and remainder.endswith(")") and remainder.count("(") == 1:
        remainder = remainder[1:-1].strip()
    return start_date, end_date, re.sub(r"\s+", " ", remainder).strip()


def _looks_like_company(text: str) -> bool:
    norm = normalize(text)
    return any(re.search(r"(?<![a-z0-9])" + re.escape(hint) + r"(?![a-z0-9])", norm) for hint in _COMPANY_HINTS)


def _looks_like_role(text: str) -> bool:
    norm = normalize(text)
    return any(re.search(r"(?<![a-z])" + re.escape(kw) + r"(?![a-z])", norm) for kw in _ROLE_KEYWORDS)


def _has_title_company_separator(text: str) -> bool:
    if not text:
        return False
    if any(sep in text for sep in ("|", "—", "–", " - ")):
        return True
    return re.search(r"\s+(?:tai|at|@)\s+", _fold_accents_1to1(text), flags=re.IGNORECASE) is not None


def _split_title_company(text: str) -> tuple[str, str]:
    cleaned = unicodedata.normalize("NFC", text.strip(" -•*|\t"))
    if not cleaned:
        return "", ""

    folded = _fold_accents_1to1(cleaned)
    m = re.search(r"\s+(?:tai|at|@)\s+", folded, flags=re.IGNORECASE)
    if m:
        return cleaned[: m.start()].strip(), cleaned[m.end() :].strip()

    parts = [p.strip() for p in re.split(r"\s*[|–—]\s*|\s+-\s+", cleaned) if p.strip()]
    if len(parts) >= 2:
        first, second = parts[0], parts[1]
        if _looks_like_company(first) and not _looks_like_company(second):
            return second, first
        if _looks_like_role(second) and not _looks_like_role(first) and not _looks_like_company(second):
            return second, first
        return first, second
    return cleaned, ""


def _extract_experiences(lines: list[str]) -> list[dict[str, Any]]:
    if not lines:
        return []

    blocks: list[tuple[date, date | None, str, list[str]]] = []
    pending_headers: list[str] = []

    for raw_line in lines:
        line = raw_line.strip()
        if not line:
            continue
        is_bullet = line.startswith(("-", "•", "*", "▪", "+"))
        start_date, end_date, remainder = _parse_date_range(line)
        if start_date is not None and not is_bullet:
            parts: list[str] = []
            if pending_headers:
                parts.extend(pending_headers[-2:])
            if remainder:
                parts.append(remainder)
            if len(parts) == 1:
                header_text = parts[0]
            elif len(parts) >= 2 and not any(_has_title_company_separator(p) for p in parts):
                header_text = " | ".join(parts[:2])
            else:
                header_text = parts[-1] if parts else ""
            pending_headers = []
            blocks.append((start_date, end_date, header_text, []))
            continue

        if blocks and not is_bullet and len(blocks[-1][3]) == 0:
            s_date, e_date, current_header, desc = blocks[-1]
            if not current_header:
                blocks[-1] = (s_date, e_date, line, desc)
                continue
            # Mẫu TopCV thường ghi "01/2022 - 03/2024 Công ty X" ở dòng 1 và chức danh ở dòng 2.
            if (
                not _has_title_company_separator(current_header)
                and len(line) <= 100
                and not line.endswith(".")
                and (
                    _looks_like_company(current_header)
                    or _looks_like_role(line)
                    or _looks_like_company(line)
                    or _looks_like_role(current_header)
                )
            ):
                blocks[-1] = (s_date, e_date, f"{current_header} | {line}", desc)
                continue

        if not is_bullet and _parse_date_range(line)[0] is None and (
            _has_title_company_separator(line)
            or _looks_like_company(line)
            or (_looks_like_role(line) and len(line) <= 80 and not line.endswith("."))
        ):
            # Có thể là dòng công ty/chức danh ngay trước dòng thời gian
            if not blocks or len(blocks[-1][3]) > 0:
                pending_headers.append(line)
                if len(pending_headers) > 2:
                    pending_headers = pending_headers[-2:]
                continue

        if blocks:
            blocks[-1][3].append(line.lstrip("-•*▪+ \t"))
        else:
            pending_headers.append(line)
            if len(pending_headers) > 2:
                pending_headers = pending_headers[-2:]

    results: list[dict[str, Any]] = []
    for start_date, end_date, header_text, desc_lines in blocks:
        title, company = _split_title_company(header_text)
        if not title:
            continue
        if not company:
            company = "Chưa rõ"
        description = "\n".join(d for d in desc_lines if d).strip() or None
        results.append(
            {
                "title": title[:150],
                "company": company[:150],
                "start_date": start_date.isoformat(),
                "end_date": end_date.isoformat() if end_date is not None else None,
                "description": description,
            }
        )
    return results


def _looks_like_school(text: str) -> bool:
    norm = normalize(text)
    return any(hint in norm for hint in _SCHOOL_HINTS)


_GPA_TAIL_RE = re.compile(
    r"\s*(?:[|–—,-]\s*)?(?:GPA|CPA|Điểm\s*trung\s*bình)\s*[:：]?\s*\d+(?:[.,]\d+)?(?:\s*/\s*\d+(?:[.,]\d+)?)?.*$",
    flags=re.IGNORECASE,
)


def _strip_gpa(text: str) -> str:
    return _GPA_TAIL_RE.sub("", text).strip(" |–—,-:\t")


def _extract_degree_and_remainder(text: str) -> tuple[str | None, str | None]:
    nfc = unicodedata.normalize("NFC", text).strip()
    folded = _fold_accents_1to1(nfc).lower()
    for hint, label in _DEGREE_HINTS:
        m = re.search(r"(?<![a-z])" + re.escape(hint) + r"(?![a-z])", folded)
        if m:
            rest = nfc[m.end() :].strip(" :-–—|.,")
            # Bỏ cụm dẫn tiếng Anh/Việt như "of", "in", "ngành", "chuyên ngành"
            rest = re.sub(
                r"^(?:of|in|ngành|chuyên\s*ngành)\s*[:：]?\s*",
                "",
                rest,
                flags=re.IGNORECASE,
            ).strip()
            rest = _strip_gpa(rest)
            return label[:100], (rest or None)
    return None, None


def _extract_educations(lines: list[str]) -> list[dict[str, Any]]:
    if not lines:
        return []

    groups: list[list[str]] = []
    for raw_line in lines:
        line = raw_line.strip(" -•*▪\t")
        if not line:
            continue
        has_school = _looks_like_school(line)
        has_range = _parse_date_range(line)[0] is not None
        prev_has_school = bool(groups) and any(_looks_like_school(x) for x in groups[-1])
        prev_has_range = bool(groups) and any(_parse_date_range(x)[0] is not None for x in groups[-1])
        if not groups or (has_school and prev_has_school) or (has_range and prev_has_range):
            groups.append([line])
        else:
            groups[-1].append(line)

    results: list[dict[str, Any]] = []
    for group in groups:
        school = ""
        major: str | None = None
        degree: str | None = None
        start_date: date | None = None
        end_date: date | None = None

        for line in group:
            s_date, e_date, remainder = _parse_date_range(line)
            if s_date is not None and start_date is None:
                start_date, end_date = s_date, e_date
                line = remainder
            if not line:
                continue

            parts = [p.strip() for p in re.split(r"\s*[|–—]\s*|\s+-\s+", line) if p.strip()]
            for part in parts:
                cleaned_part = _strip_gpa(part)
                if not cleaned_part:
                    continue
                if _looks_like_school(cleaned_part) and not school:
                    school = cleaned_part
                    continue
                deg, deg_rest = _extract_degree_and_remainder(cleaned_part)
                if deg and not degree:
                    degree = deg
                    if deg_rest and not major:
                        major = deg_rest
                    continue
                if ":" in cleaned_part:
                    lbl, val = cleaned_part.split(":", 1)
                    norm_lbl = normalize(lbl)
                    if norm_lbl in ("chuyen nganh", "nganh", "major", "specialization") and val.strip():
                        major = val.strip()
                        continue
                    if norm_lbl in ("bang cap", "trinh do", "degree") and val.strip():
                        degree = val.strip()
                        continue
                if not school:
                    school = cleaned_part
                elif not major and "gpa" not in normalize(cleaned_part):
                    major = cleaned_part

        if school:
            results.append(
                {
                    "school": school[:200],
                    "major": major[:150] if major else None,
                    "degree": degree[:100] if degree else None,
                    "start_date": start_date.isoformat() if start_date is not None else None,
                    "end_date": end_date.isoformat() if end_date is not None else None,
                }
            )
    return results


def extract_structured_cv(text: str, skill_catalog: list[dict[str, Any]] | None = None) -> dict[str, Any]:
    """Trích xuất có cấu trúc: vị trí mong muốn, kỹ năng, kinh nghiệm, học vấn."""
    sections = _split_sections(_noi_tu_bi_ngat(text))
    return {
        "desired_position": _extract_desired_position(sections),
        "skills": _extract_skills(text, sections["skills"], skill_catalog),
        "experiences": _extract_experiences(sections["experience"]),
        "educations": _extract_educations(sections["education"]),
    }

