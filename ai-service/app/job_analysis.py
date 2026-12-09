"""Phân tích tin tuyển dụng (M27/FR-15).

Trích yêu cầu kỹ năng từ văn bản tin (mô tả + yêu cầu kỹ năng thô) dựa trên danh mục
kỹ năng do backend gửi kèm (tên chuẩn + aliases). Tên chuẩn được ưu tiên; phần yêu cầu
kỹ năng gõ tay không khớp danh mục vẫn được giữ lại để backend tự quyết định.
"""

import re
import unicodedata

_SPLIT = re.compile(r"[,;/\n\r|]+")


def normalize(text: str) -> str:
    """Chuẩn hoá để so khớp: bỏ dấu tiếng Việt, viết thường, gộp khoảng trắng."""
    if not text:
        return ""
    value = unicodedata.normalize("NFD", text)
    value = "".join(ch for ch in value if unicodedata.category(ch) != "Mn")
    value = value.replace("đ", "d").replace("Đ", "D")
    return re.sub(r"\s+", " ", value).strip().lower()


def _item_value(item, key: str):
    if isinstance(item, dict):
        return item.get(key)
    return getattr(item, key, None)


def _has_non_ascii(text: str) -> bool:
    return any(ord(ch) > 127 for ch in unicodedata.normalize("NFC", text))


def _is_ascii_alnum_short(needle: str) -> bool:
    return bool(re.fullmatch(r"[A-Za-z0-9]{1,2}", needle))


def _is_ascii_short_or_symbol(needle: str) -> bool:
    return not _has_non_ascii(needle) and (
        len(needle) <= 3 or bool(re.search(r"[^A-Za-z0-9\s]", needle))
    )


def _contains_needle(raw_combined: str, norm_combined: str, needle: str) -> bool:
    stripped = needle.strip()
    if not stripped:
        return False

    if _is_ascii_alnum_short(stripped):
        variants = {stripped, stripped.upper()}
        joined = "|".join(re.escape(v) for v in sorted(variants))
        pattern = r"(?<![\w])(?:" + joined + r")(?![\w+#.])"
        return re.search(pattern, raw_combined) is not None

    if _is_ascii_short_or_symbol(stripped):
        left = r"(?<![\w.])" if stripped.startswith(".") else r"(?<![\w])"
        pattern = left + re.escape(stripped) + r"(?![\w+#])"
        return re.search(pattern, raw_combined, flags=re.IGNORECASE) is not None

    norm_needle = normalize(stripped)
    if not norm_needle:
        return False
    pattern = r"(?<![a-z0-9])" + re.escape(norm_needle) + r"(?![a-z0-9])"
    return re.search(pattern, norm_combined) is not None


def _catalog_entries(catalog) -> tuple[list[tuple[str, str]], dict[str, tuple[str, bool]]]:
    entries: list[tuple[str, str]] = []
    lookup: dict[str, tuple[str, bool]] = {}
    for item in catalog or []:
        name = (_item_value(item, "name") or "").strip()
        if not name:
            continue
        aliases = _item_value(item, "aliases") or []
        for needle in [name, *aliases]:
            stripped = str(needle or "").strip()
            key = normalize(stripped)
            if not key:
                continue
            entries.append((stripped, name))
            is_short_ascii = not _has_non_ascii(stripped) and len(stripped) <= 3
            lookup.setdefault(key, (name, is_short_ascii))
    return entries, lookup


def extract_skills(required_skills: str | None, description: str | None, catalog) -> list[str]:
    """Trả danh sách kỹ năng không trùng; ưu tiên tên chuẩn trong danh mục."""
    entries, lookup = _catalog_entries(catalog)
    found: list[str] = []
    seen: set[str] = set()

    def add(name: str) -> None:
        key = normalize(name)
        if not key or key in seen:
            return
        seen.add(key)
        found.append(name)

    combined_raw = re.sub(
        r"\s+",
        " ",
        unicodedata.normalize("NFC", "\n".join([required_skills or "", description or ""])),
    ).strip()
    combined_norm = normalize("\n".join([required_skills or "", description or ""]))

    for needle, canonical in entries:
        if _contains_needle(combined_raw, combined_norm, needle):
            add(canonical)

    for token in _SPLIT.split(required_skills or ""):
        token = token.strip(" .-•\t")
        if not token:
            continue
        match = lookup.get(normalize(token))
        if match is not None:
            canonical, is_short_ascii = match
            if _has_non_ascii(token) and is_short_ascii:
                add(token)
            else:
                add(canonical)
        else:
            add(token)

    return found


def merge_skills(
    extracted_skills: list[str] | None,
    selected_skills: list[str] | None,
    catalog,
) -> list[str]:
    """Chuẩn hoá và gộp danh sách kỹ năng trích được với kỹ năng NTD đã chọn, chống trùng."""
    _, lookup = _catalog_entries(catalog)
    merged: list[str] = []
    seen: set[str] = set()

    def add(raw_name: str | None) -> None:
        token = re.sub(r"\s+", " ", (raw_name or "")).strip()
        if not token:
            return
        match = lookup.get(normalize(token))
        if match is not None:
            canonical, is_short_ascii = match
            resolved = token if (_has_non_ascii(token) and is_short_ascii) else canonical
        else:
            resolved = token
        key = normalize(resolved)
        if key and key not in seen:
            seen.add(key)
            merged.append(resolved)

    for item in extracted_skills or []:
        add(item)
    for item in selected_skills or []:
        add(item)
    return merged


_NO_EXP_PATTERNS = (
    r"khong\s+yeu\s+cau\s+kinh\s+nghiem",
    r"chua\s+co\s+kinh\s+nghiem",
    r"khong\s+can\s+kinh\s+nghiem",
    r"no\s+experience\s+required",
    r"0\s*(?:\+)?\s*(?:nam\s+kinh\s+nghiem|years?\s+(?:of\s+)?experience)",
)

_YEAR_EXP_PATTERNS = (
    r"(\d+(?:[.,]\d+)?)\s*(?:[-–~]\s*\d+(?:[.,]\d+)?)?\s*\+?\s*nam\s+(?:[\w/]+\s+){0,3}kinh\s+nghiem",
    r"kinh\s+nghiem[^.\n]{0,25}?(\d+(?:[.,]\d+)?)\s*(?:[-–~]\s*\d+(?:[.,]\d+)?)?\s*\+?\s*nam",
    r"(\d+(?:[.,]\d+)?)\s*(?:[-–]|to)?\s*(?:\d+(?:[.,]\d+)?)?\s*\+?\s*(?:years?|yrs?)(?:\s+of)?\s+(?:[\w/]+\s+){0,3}experience",
    r"experience[^.\n]{0,25}?(\d+(?:[.,]\d+)?)\s*\+?\s*(?:years?|yrs?)",
)

_MONTH_EXP_PATTERNS = (
    r"(\d+)\s*thang\s+(?:[\w/]+\s+){0,2}kinh\s+nghiem",
    r"(\d+)\s*months?\s+(?:of\s+)?(?:[\w/]+\s+){0,2}experience",
)


def extract_min_experience(
    title: str | None,
    description: str | None,
    required_skills: str | None = None,
) -> float | None:
    """Trích số năm kinh nghiệm tối thiểu từ văn bản tin khi nhà tuyển dụng bỏ trống."""
    combined = normalize("\n".join([title or "", description or "", required_skills or ""]))
    if not combined:
        return None

    for pattern in _NO_EXP_PATTERNS:
        if re.search(pattern, combined):
            return 0.0

    for pattern in _YEAR_EXP_PATTERNS:
        match = re.search(pattern, combined)
        if match:
            try:
                years = float(match.group(1).replace(",", "."))
            except ValueError:
                continue
            if 0.0 <= years <= 20.0:
                return round(years, 1)

    for pattern in _MONTH_EXP_PATTERNS:
        match = re.search(pattern, combined)
        if match:
            try:
                months = int(match.group(1))
            except ValueError:
                continue
            if 1 <= months <= 240:
                return round(months / 12.0, 1)

    return None


def _match_level_in_text(norm_text: str, allow_single_lead_or_mid: bool) -> str | None:
    if not norm_text:
        return None

    lead_phrases = (
        r"tech\s+lead",
        r"team\s+lead",
        r"lead\s+developer",
        r"lead\s+engineer",
        r"principal",
        r"staff\s+engineer",
        r"architect",
        r"truong\s+nhom",
        r"truong\s+phong",
    )
    if allow_single_lead_or_mid:
        lead_phrases = (*lead_phrases, r"lead", r"leader")

    level_rules: list[tuple[str, tuple[str, ...]]] = [
        ("LEAD", lead_phrases),
        ("SENIOR", (r"senior", r"sr\.?", r"chuyen\s+gia", r"cao\s+cap")),
        (
            "MID",
            (r"middle", r"mid-level", r"mid\s+level", r"mid")
            if allow_single_lead_or_mid
            else (r"middle", r"mid-level", r"mid\s+level"),
        ),
        ("JUNIOR", (r"junior", r"jr\.?", r"fresher", r"moi\s+ra\s+truong")),
        ("INTERN", (r"internship", r"intern", r"thuc\s+tap\s+sinh", r"thuc\s+tap", r"tts")),
    ]

    for level, patterns in level_rules:
        for pat in patterns:
            if re.search(r"(?<![a-z0-9])" + pat + r"(?![a-z0-9])", norm_text):
                return level
    return None


def extract_job_level(
    title: str | None,
    description: str | None,
    required_skills: str | None = None,
) -> str | None:
    """Trích cấp bậc (INTERN/JUNIOR/MID/SENIOR/LEAD) ưu tiên từ tiêu đề rồi mới tới mô tả."""
    from_title = _match_level_in_text(normalize(title or ""), allow_single_lead_or_mid=True)
    if from_title is not None:
        return from_title
    body = normalize("\n".join([description or "", required_skills or ""]))
    return _match_level_in_text(body, allow_single_lead_or_mid=False)


def build_job_text(
    title: str | None,
    description: str | None,
    required_skills: str | None,
    min_experience: float | None,
    job_level: str | None,
    location: str | None,
    work_type: str | None,
    industry: str | None,
) -> str:
    """Ghép văn bản tin để sinh vector; giữ thứ tự trường ổn định để vector tái lập."""
    title = (title or "").strip()
    description = (description or "").strip()
    required_skills = (required_skills or "").strip()
    job_level = (job_level or "").strip()
    location = (location or "").strip()
    work_type = (work_type or "").strip()
    industry = (industry or "").strip()

    lines: list[str] = []
    if title:
        lines.append("Chuc danh: " + title)
    if industry:
        lines.append("Nganh nghe: " + industry)
    if job_level:
        lines.append("Cap bac: " + job_level)
    if min_experience is not None:
        lines.append(f"Kinh nghiem toi thieu: {min_experience} nam")
    if location:
        lines.append("Dia diem: " + location)
    if work_type:
        lines.append("Hinh thuc lam viec: " + work_type)
    if required_skills:
        lines.append("Ky nang yeu cau: " + required_skills)
    if description:
        lines.append("Mo ta cong viec: " + description)
    return "\n".join(lines).strip()
