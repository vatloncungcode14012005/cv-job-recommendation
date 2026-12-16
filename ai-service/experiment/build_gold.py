"""Buoc 2: gan nhan vang (gold) ky nang cho 27 CV theo quy tac viet ro.

Quy tac R1 (ghi trong bao cao):
  gold(CV) = { ky nang trong danh muc : ten hoac bi danh cua ky nang xuat hien trong
  van ban CV nhu mot tu tron ven (khong phan biet hoa/thuong, khong phan biet dau) }.

Quy tac R2 (phu dinh): neu cau chua lan xuat hien co dau hieu phu dinh
  ("khong biet", "chua tung dung", "chua su dung", "khong su dung", "chua biet",
   "khong thanh thao", "chua lam") thi ky nang do KHONG duoc tinh la gold.

Chay tu thu muc ai-service:
    ./.venv/Scripts/python.exe experiment/build_gold.py
Ket qua: data/eval-real/gold_skills.json
"""
from __future__ import annotations

import json
import os
import re
import shutil
import subprocess
import sys
import unicodedata
from pathlib import Path

AI_DIR = Path(__file__).resolve().parents[1]
ROOT = AI_DIR.parent
DATA = AI_DIR / "data" / "eval-real"


def resolve_psql() -> str:
    on_path = shutil.which("psql")
    if on_path:
        return on_path
    found = sorted(Path(r"C:\Program Files\PostgreSQL").glob("*/bin/psql.exe"), reverse=True)
    if found:
        return str(found[0])
    return r"C:\Program Files\PostgreSQL\17\bin\psql.exe"


PSQL = resolve_psql()

NEGATION_CUES = (
    "khong biet", "chua tung dung", "chua tung su dung", "chua su dung",
    "khong su dung", "chua biet", "khong thanh thao", "chua lam",
    "chua co kinh nghiem", "khong dung",
)


def load_env() -> dict[str, str]:
    env: dict[str, str] = {}
    for line in (ROOT / ".env").read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, value = line.split("=", 1)
        env[key.strip()] = value.strip()
    return env


def sql(query: str, env: dict[str, str]) -> str:
    result = subprocess.run(
        [PSQL, "-h", "localhost", "-U", env["DB_USER"], "-d", env["DB_NAME"], "-Atc", query],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
        env={**os.environ, "PGPASSWORD": env["DB_PASSWORD"]},
    )
    if result.returncode != 0:
        raise RuntimeError(f"psql loi: {(result.stderr or '').strip()}")
    return (result.stdout or "").strip()


def normalize(value: str) -> str:
    """Bo dau tieng Viet, viet thuong, gop khoang trang — cung quy uoc voi app.job_analysis."""
    value = unicodedata.normalize("NFD", value or "")
    value = "".join(ch for ch in value if unicodedata.category(ch) != "Mn")
    value = value.replace("đ", "d").replace("Đ", "D")
    return re.sub(r"\s+", " ", value).lower().strip()


def load_catalog(env: dict[str, str]) -> list[dict]:
    raw = sql(
        "select json_agg(json_build_object('category_id', category_id, 'name', name, "
        "'aliases', coalesce(aliases, '[]'::jsonb)) order by category_id) "
        "from danh_muc where type = 'SKILL' and is_active",
        env,
    )
    return json.loads(raw)


def build_patterns(catalog: list[dict]) -> list[dict]:
    patterns = []
    for item in catalog:
        needles = [item["name"], *(item.get("aliases") or [])]
        compiled = []
        for needle in needles:
            if not needle or not str(needle).strip():
                continue
            token = normalize(str(needle))
            if len(token) < 1:
                continue
            # tu tron ven: khong dinh chu/so o hai dau
            compiled.append((token, re.compile(r"(?<![a-z0-9])" + re.escape(token) + r"(?![a-z0-9])")))
        if compiled:
            patterns.append({"category_id": item["category_id"], "name": item["name"],
                             "needles": compiled})
    return patterns


def is_negated(normalized_text: str, start: int) -> bool:
    window = normalized_text[max(0, start - 70):start]
    return any(cue in window for cue in NEGATION_CUES)


def annotate(text: str, patterns: list[dict]) -> list[dict]:
    normalized = normalize(text)
    found = []
    for pattern in patterns:
        hit = False
        for token, regex in pattern["needles"]:
            match = regex.search(normalized)
            while match is not None:
                if not is_negated(normalized, match.start()):
                    hit = True
                    break
                match = regex.search(normalized, match.end())
            if hit:
                break
        if hit:
            found.append({"category_id": pattern["category_id"], "name": pattern["name"]})
    found.sort(key=lambda item: item["category_id"])
    return found


def main() -> int:
    env = load_env()
    catalog = load_catalog(env)
    patterns = build_patterns(catalog)
    print(f"danh muc: {len(catalog)} ky nang, {len(patterns)} mau khop")

    records = json.loads((DATA / "cv_data.json").read_text(encoding="utf-8"))
    gold: dict[str, list[dict]] = {}
    for record in records:
        skills = annotate(record["text"], patterns)
        gold[record["cv_id"]] = skills
        predicted = {item["category_id"] for item in record["predicted_skills"] if item["category_id"]}
        truth = {item["category_id"] for item in skills}
        print(f"  {record['cv_id']} {record['group']}/{record['variant']}: "
              f"gold {len(truth)} | may {len(predicted)} | dung {len(truth & predicted)} | "
              f"thua {len(predicted - truth)} | thieu {len(truth - predicted)}")

    (DATA / "gold_skills.json").write_text(
        json.dumps(gold, ensure_ascii=False, indent=1), encoding="utf-8")
    total_gold = sum(len(v) for v in gold.values())
    total_pred = sum(len({i["category_id"] for i in r["predicted_skills"] if i["category_id"]})
                     for r in records)
    print(f"tong: gold {total_gold} ky nang, may {total_pred} ky nang")
    return 0


if __name__ == "__main__":
    sys.exit(main())
