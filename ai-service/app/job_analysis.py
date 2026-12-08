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


def _catalog_lookup(catalog) -> dict[str, str]:
    lookup: dict[str, str] = {}
    for item in catalog or []:
        name = (_item_value(item, "name") or "").strip()
        if not name:
            continue
        aliases = _item_value(item, "aliases") or []
        for needle in [name, *aliases]:
            key = normalize(needle)
            if key:
                lookup.setdefault(key, name)
    return lookup


def _contains(text: str, needle: str) -> bool:
    pattern = r"(?<![a-z0-9])" + re.escape(needle) + r"(?![a-z0-9])"
    return re.search(pattern, text) is not None


def extract_skills(required_skills: str | None, description: str | None, catalog) -> list[str]:
    """Trả danh sách kỹ năng không trùng; ưu tiên tên chuẩn trong danh mục."""
    lookup = _catalog_lookup(catalog)
    found: list[str] = []
    seen: set[str] = set()

    def add(name: str) -> None:
        key = normalize(name)
        if not key or key in seen:
            return
        seen.add(key)
        found.append(name)

    combined = normalize("\n".join([required_skills or "", description or ""]))

    for key, canonical in lookup.items():
        if _contains(combined, key):
            add(canonical)

    for token in _SPLIT.split(required_skills or ""):
        token = token.strip(" .-•\t")
        if not token:
            continue
        add(lookup.get(normalize(token), token))

    return found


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
