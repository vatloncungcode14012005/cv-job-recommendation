"""Buoc 1 cua thuc nghiem AI: chay 27 CV that qua ai-service va luu ket qua.

Chay tu thu muc ai-service:
    ./.venv/Scripts/python.exe experiment/prepare_cv.py

Goi dung endpoint that `/internal/v1/cv-analysis/extract`, gui kem danh muc ky nang
(doc tu PostgreSQL, giong backend) de ky nang trich duoc co category_id.

Ket qua: data/eval-real/cv_data.json va data/eval-real/cv_digest.txt.
"""
from __future__ import annotations

import json
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

import httpx

AI_DIR = Path(__file__).resolve().parents[1]
ROOT = AI_DIR.parent
OUT_DIR = AI_DIR / "data" / "eval-real"
CV_DIR = ROOT / "db" / "data" / "data" / "cv"


def resolve_psql() -> str:
    on_path = shutil.which("psql")
    if on_path:
        return on_path
    found = sorted(Path(r"C:\Program Files\PostgreSQL").glob("*/bin/psql.exe"), reverse=True)
    if found:
        return str(found[0])
    return r"C:\Program Files\PostgreSQL\17\bin\psql.exe"


PSQL = resolve_psql()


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


def skill_catalog(env: dict[str, str]) -> str:
    query = (
        "select json_agg(json_build_object("
        "'category_id', category_id, 'name', name, 'aliases', coalesce(aliases, '[]'::jsonb)) "
        "order by category_id) from danh_muc where type = 'SKILL' and is_active"
    )
    return sql(query, env)


def main() -> int:
    env = load_env()
    base = env.get("AI_SERVICE_URL", "http://localhost:8000")
    headers = {"X-Service-Token": env.get("SERVICE_TOKEN", "")}
    catalog = skill_catalog(env)
    catalog_count = len(json.loads(catalog))
    print(f"danh muc ky nang: {catalog_count} muc")

    files = sorted(p for p in CV_DIR.rglob("*") if p.is_file())
    print(f"tim thay {len(files)} CV")

    records = []
    with httpx.Client(base_url=base, timeout=300.0, headers=headers) as client:
        for index, path in enumerate(files, start=1):
            with open(path, "rb") as handle:
                response = client.post(
                    "/internal/v1/cv-analysis/extract",
                    files={"file": (path.name, handle, "application/pdf")},
                    data={"skill_catalog": catalog},
                )
            if response.status_code >= 400:
                print(f"  [{index}] LOI {path.name}: {response.status_code} {response.text[:150]}")
                continue
            data = response.json()
            skills = data.get("skills") or []
            records.append({
                "cv_id": f"cv{index:02d}",
                "file": path.name,
                "variant": path.parent.name,
                "group": path.parent.parent.name,
                "language": data.get("language"),
                "desired_position": data.get("desired_position"),
                "text": data.get("text") or "",
                "predicted_skills": [
                    {"name": item.get("name"), "category_id": item.get("category_id")}
                    for item in skills
                ],
                "experiences": data.get("experiences") or [],
                "educations": data.get("educations") or [],
            })
            mapped = sum(1 for item in skills if item.get("category_id"))
            print(f"  [{index}] {path.parent.parent.name}/{path.parent.name} | "
                  f"{len(skills)} ky nang ({mapped} khop danh muc)")

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    (OUT_DIR / "cv_data.json").write_text(
        json.dumps(records, ensure_ascii=False, indent=1), encoding="utf-8")

    lines = []
    for record in records:
        text = record["text"]
        lines.append("=" * 90)
        lines.append(f"{record['cv_id']} | {record['group']}/{record['variant']} | {record['file']}")
        lines.append(f"vi tri mong muon: {record['desired_position']}")
        lowered = text.lower()
        positions = [lowered.find(key) for key in ("kỹ năng", "skills", "chuyên môn", "công nghệ")]
        positions = [p for p in positions if p >= 0]
        start = min(positions) if positions else 0
        snippet = text[max(0, start - 300): start + 1600]
        snippet = re.sub(r"[ \t]+", " ", snippet)
        lines.append("--- doan van ---")
        lines.append(snippet.strip())
        names = [item["name"] for item in record["predicted_skills"]]
        mapped = [item["name"] for item in record["predicted_skills"] if item["category_id"]]
        lines.append(f"--- may trich duoc ({len(names)}, khop danh muc {len(mapped)}) ---")
        lines.append(", ".join(names))
    (OUT_DIR / "cv_digest.txt").write_text("\n".join(lines), encoding="utf-8")
    print(f"ghi xong {OUT_DIR / 'cv_data.json'} va {OUT_DIR / 'cv_digest.txt'}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
