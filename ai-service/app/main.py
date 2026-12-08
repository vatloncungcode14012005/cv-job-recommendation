import hmac
import os
from datetime import date
from io import BytesIO

import pymupdf
from docx import Document
from fastapi import Depends, FastAPI, File, Header, HTTPException, UploadFile
from pydantic import BaseModel, Field

from app.embeddings import MODEL_NAME, Embedder, ModelUnavailableError, get_embedder
from app.job_analysis import build_job_text, extract_skills
from app.recommendations import ALPHA, BETA, GAMMA, score_candidates, score_profiles, weights_valid

MAX_BYTES = 5 * 1024 * 1024

app = FastAPI(title="AI Service", version="0.5.0")


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok", "service": "ai-service"}


def _kiem_token(token: str | None) -> None:
    """Chỉ chặn khi SERVICE_TOKEN được cấu hình (chạy local mặc định để trống)."""
    expected = os.getenv("SERVICE_TOKEN", "")
    if expected and not hmac.compare_digest(expected, token or ""):
        raise HTTPException(
            status_code=401,
            detail={"code": "AI_UNAUTHORIZED", "message": "Token nội bộ không hợp lệ."},
        )


class EmbeddingRequest(BaseModel):
    text: str = Field(default="", description="Văn bản hồ sơ đã ghép từ vị trí/kỹ năng/kinh nghiệm/học vấn")


class SkillCatalogItem(BaseModel):
    name: str = Field(default="", description="Tên chuẩn của kỹ năng trong danh mục")
    aliases: list[str] = Field(default_factory=list, description="Tên gọi khác/biệt danh")


class JobAnalysisRequest(BaseModel):
    job_id: int | None = None
    title: str = ""
    description: str = ""
    required_skills: str = ""
    skills: list[str] = Field(default_factory=list, description="Kỹ năng nhà tuyển dụng đã chọn")
    min_experience: float | None = None
    job_level: str | None = None
    location: str | None = None
    work_type: str | None = None
    industry: str | None = None
    skill_catalog: list[SkillCatalogItem] = Field(default_factory=list)


class RecommendationSkill(BaseModel):
    category_id: int | None = None
    name: str = ""


class RecommendationExperience(BaseModel):
    start_date: date | None = None
    end_date: date | None = None


class RecommendationProfile(BaseModel):
    profile_id: int | None = None
    location: str | None = None
    desired_salary_min: float | None = None
    work_type: str | None = None
    skills: list[RecommendationSkill] = Field(default_factory=list)
    experiences: list[RecommendationExperience] = Field(default_factory=list)


class RecommendationJobSkill(BaseModel):
    category_id: int | None = None
    name: str = ""
    weight: int | None = None


class RecommendationJob(BaseModel):
    job_id: int | None = None
    sim_semantic: float = 0.0
    min_experience: float | None = None
    job_level: str | None = None
    location: str | None = None
    salary_max: float | None = None
    work_type: str | None = None
    skills: list[RecommendationJobSkill] = Field(default_factory=list)


class RecommendationRequest(BaseModel):
    profile: RecommendationProfile
    jobs: list[RecommendationJob] = Field(default_factory=list)
    alpha: float = ALPHA
    beta: float = BETA
    gamma: float = GAMMA
    as_of: date | None = None


class JobCandidateSkill(BaseModel):
    category_id: int | None = None
    name: str = ""


class JobCandidateExperience(BaseModel):
    start_date: date | None = None
    end_date: date | None = None


class JobCandidateProfile(BaseModel):
    profile_id: int | None = None
    sim_semantic: float = 0.0
    location: str | None = None
    desired_salary_min: float | None = None
    work_type: str | None = None
    skills: list[JobCandidateSkill] = Field(default_factory=list)
    experiences: list[JobCandidateExperience] = Field(default_factory=list)


class JobRecommendationTarget(BaseModel):
    job_id: int | None = None
    location: str | None = None
    salary_max: float | None = None
    min_experience: float | None = None
    job_level: str | None = None
    skills: list[RecommendationJobSkill] = Field(default_factory=list)


class JobRecommendationRequest(BaseModel):
    job: JobRecommendationTarget
    profiles: list[JobCandidateProfile] = Field(default_factory=list)
    alpha: float = ALPHA
    beta: float = BETA
    gamma: float = GAMMA
    as_of: date | None = None


def _doc_pdf(data: bytes) -> tuple[str, int]:
    with pymupdf.open(stream=data, filetype="pdf") as document:
        text = "\n".join(page.get_text() for page in document)
        return text, document.page_count


def _doc_docx(data: bytes) -> tuple[str, int]:
    document = Document(BytesIO(data))
    lines = [paragraph.text.strip() for paragraph in document.paragraphs if paragraph.text.strip()]
    for table in document.tables:
        for row in table.rows:
            cells = [cell.text.strip() for cell in row.cells if cell.text.strip()]
            if cells:
                lines.append(" | ".join(cells))
    return "\n".join(lines), 1


@app.post("/internal/v1/cv-analysis/extract")
async def extract_cv(
    file: UploadFile = File(...),
    x_service_token: str | None = Header(default=None, alias="X-Service-Token"),
) -> dict:
    """Trích xuất văn bản thô từ CV PDF/DOCX (M10). M42 bổ sung kỹ năng/kinh nghiệm/học vấn."""
    _kiem_token(x_service_token)

    data = await file.read()
    if not data:
        raise HTTPException(
            status_code=400,
            detail={"code": "CV_EMPTY_FILE", "message": "Vui lòng chọn tệp CV để tải lên."},
        )
    if len(data) > MAX_BYTES:
        raise HTTPException(
            status_code=413,
            detail={"code": "CV_FILE_TOO_LARGE", "message": "Chỉ nhận tệp PDF hoặc DOCX, dung lượng tối đa 5 MB."},
        )

    name = (file.filename or "").lower()
    try:
        if name.endswith(".pdf") or data[:5] == b"%PDF-":
            text, page_count = _doc_pdf(data)
        elif name.endswith(".docx") or data[:4] == b"PK\x03\x04":
            text, page_count = _doc_docx(data)
        else:
            raise HTTPException(
                status_code=415,
                detail={
                    "code": "CV_INVALID_FILE_TYPE",
                    "message": "Chỉ nhận tệp PDF hoặc DOCX, dung lượng tối đa 5 MB.",
                },
            )
    except HTTPException:
        raise
    except Exception as exception:
        raise HTTPException(
            status_code=422,
            detail={"code": "CV_EXTRACT_FAILED", "message": "Không đọc được tệp CV. Vui lòng thử tệp khác."},
        ) from exception

    text = text.strip()
    if not text:
        raise HTTPException(
            status_code=422,
            detail={
                "code": "CV_EXTRACT_EMPTY",
                "message": "Không đọc được văn bản trong CV. Vui lòng nhập tay thông tin.",
            },
        )

    return {"text": text, "page_count": page_count}


@app.post("/internal/v1/embeddings/profile")
def embed_profile(
    payload: EmbeddingRequest,
    embedder: Embedder = Depends(get_embedder),
    x_service_token: str | None = Header(default=None, alias="X-Service-Token"),
) -> dict:
    """Sinh vector 384 chiều cho văn bản hồ sơ ứng viên (M44, dùng cho M14–M17)."""
    _kiem_token(x_service_token)

    text = payload.text.strip()
    if not text:
        raise HTTPException(
            status_code=422,
            detail={
                "code": "AI_TEXT_EMPTY",
                "message": "Không sinh được vector: văn bản hồ sơ đang trống.",
            },
        )

    try:
        vector = embedder.encode(text)
    except ModelUnavailableError as exception:
        raise HTTPException(
            status_code=503,
            detail={
                "code": "AI_MODEL_UNAVAILABLE",
                "message": "Dịch vụ AI chưa sẵn sàng sinh vector. Vui lòng thử lại sau.",
            },
        ) from exception

    return {"vector": vector, "model": MODEL_NAME, "dimension": len(vector)}


@app.post("/internal/v1/job-analysis/extract")
def analyze_job(
    payload: JobAnalysisRequest,
    embedder: Embedder = Depends(get_embedder),
    x_service_token: str | None = Header(default=None, alias="X-Service-Token"),
) -> dict:
    """Trích yêu cầu kỹ năng/kinh nghiệm/cấp bậc và sinh vector 384 chiều cho tin (M27/FR-15)."""
    _kiem_token(x_service_token)

    text = build_job_text(
        title=payload.title,
        description=payload.description,
        required_skills=payload.required_skills,
        min_experience=payload.min_experience,
        job_level=payload.job_level,
        location=payload.location,
        work_type=payload.work_type,
        industry=payload.industry,
    )
    if not text:
        raise HTTPException(
            status_code=422,
            detail={
                "code": "AI_JOB_TEXT_EMPTY",
                "message": "Không phân tích được tin: nội dung tin đang trống.",
            },
        )

    skills = extract_skills(payload.required_skills, payload.description, payload.skill_catalog)
    for name in payload.skills:
        name = (name or "").strip()
        if name and name not in skills:
            skills.append(name)

    try:
        vector = embedder.encode(text)
    except ModelUnavailableError as exception:
        raise HTTPException(
            status_code=503,
            detail={
                "code": "AI_MODEL_UNAVAILABLE",
                "message": "Dịch vụ AI chưa sẵn sàng sinh vector. Vui lòng thử lại sau.",
            },
        ) from exception

    return {
        "skills": skills,
        "min_experience": payload.min_experience,
        "job_level": payload.job_level,
        "vector": vector,
        "model": MODEL_NAME,
        "dimension": len(vector),
    }


@app.post("/internal/v1/recommendations/candidate")
def recommend_candidates(
    payload: RecommendationRequest,
    x_service_token: str | None = Header(default=None, alias="X-Service-Token"),
) -> dict:
    """Chấm điểm lai hồ sơ với Top-30 tin do backend gửi sang (M15/FR-21, FR-22)."""
    _kiem_token(x_service_token)

    if not weights_valid(payload.alpha, payload.beta, payload.gamma):
        raise HTTPException(
            status_code=422,
            detail={
                "code": "AI_RECO_INVALID_WEIGHTS",
                "message": "Trọng số α, β, γ phải không âm và có tổng bằng 1.",
            },
        )

    items = score_candidates(
        payload.profile.model_dump(),
        [job.model_dump() for job in payload.jobs],
        alpha=payload.alpha,
        beta=payload.beta,
        gamma=payload.gamma,
        as_of=payload.as_of,
    )
    return {
        "alpha": payload.alpha,
        "beta": payload.beta,
        "gamma": payload.gamma,
        "items": items,
    }


@app.post("/internal/v1/recommendations/job")
def recommend_candidates_for_job(
    payload: JobRecommendationRequest,
    x_service_token: str | None = Header(default=None, alias="X-Service-Token"),
) -> dict:
    """Chấm điểm một tin với Top-30 hồ sơ ứng viên do backend gửi sang (M32/FR-23)."""
    _kiem_token(x_service_token)

    if not weights_valid(payload.alpha, payload.beta, payload.gamma):
        raise HTTPException(
            status_code=422,
            detail={
                "code": "AI_RECO_INVALID_WEIGHTS",
                "message": "Trọng số α, β, γ phải không âm và có tổng bằng 1.",
            },
        )

    items = score_profiles(
        payload.job.model_dump(),
        [profile.model_dump() for profile in payload.profiles],
        alpha=payload.alpha,
        beta=payload.beta,
        gamma=payload.gamma,
        as_of=payload.as_of,
    )
    return {
        "alpha": payload.alpha,
        "beta": payload.beta,
        "gamma": payload.gamma,
        "items": items,
    }
