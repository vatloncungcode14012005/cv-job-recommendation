import hmac
import json
import os
from datetime import date

from fastapi import Depends, FastAPI, File, Form, Header, HTTPException, UploadFile
from pydantic import BaseModel, Field

from app.cv_analysis import (
    detect_cv_language,
    extract_docx_text,
    extract_pdf_text,
    extract_structured_cv,
)
from app.embeddings import MODEL_NAME, Embedder, ModelUnavailableError, get_embedder
from app.job_analysis import (
    build_job_text,
    extract_job_level,
    extract_min_experience,
    extract_skills,
    merge_skills,
)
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
    title: str | None = ""
    description: str | None = ""
    required_skills: str | None = ""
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
    work_type: str | None = None
    skills: list[RecommendationJobSkill] = Field(default_factory=list)


class JobRecommendationRequest(BaseModel):
    job: JobRecommendationTarget
    profiles: list[JobCandidateProfile] = Field(default_factory=list)
    alpha: float = ALPHA
    beta: float = BETA
    gamma: float = GAMMA
    as_of: date | None = None


@app.post("/internal/v1/cv-analysis/extract")
async def extract_cv(
    file: UploadFile = File(...),
    skill_catalog: str | None = Form(default=None),
    x_service_token: str | None = Header(default=None, alias="X-Service-Token"),
) -> dict:
    """Trích xuất văn bản và thông tin có cấu trúc từ CV PDF/DOCX (FR-07, UC-07, M42–M43)."""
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
            text, page_count = extract_pdf_text(data)
        elif name.endswith(".docx") or data[:4] == b"PK\x03\x04":
            text, page_count = extract_docx_text(data)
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

    language = detect_cv_language(text)
    if language == "unsupported":
        raise HTTPException(
            status_code=422,
            detail={
                "code": "CV_UNSUPPORTED_LANGUAGE",
                "message": "CV không thuộc tiếng Việt hoặc tiếng Anh nên chưa hỗ trợ trích xuất.",
            },
        )

    parsed_catalog: list[dict] = []
    if skill_catalog:
        try:
            loaded = json.loads(skill_catalog)
            if isinstance(loaded, list):
                parsed_catalog = [item for item in loaded if isinstance(item, dict)]
        except ValueError:
            parsed_catalog = []

    structured = extract_structured_cv(text, parsed_catalog)
    return {
        "text": text,
        "page_count": page_count,
        "language": language,
        "desired_position": structured["desired_position"],
        "skills": structured["skills"],
        "experiences": structured["experiences"],
        "educations": structured["educations"],
    }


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

    resolved_min_exp = (
        payload.min_experience
        if payload.min_experience is not None
        else extract_min_experience(payload.title, payload.description, payload.required_skills)
    )
    resolved_job_level = (payload.job_level or "").strip().upper() or extract_job_level(
        payload.title, payload.description, payload.required_skills
    )

    text = build_job_text(
        title=payload.title,
        description=payload.description,
        required_skills=payload.required_skills,
        min_experience=resolved_min_exp,
        job_level=resolved_job_level,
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

    extracted = extract_skills(payload.required_skills, payload.description, payload.skill_catalog)
    skills = merge_skills(extracted, payload.skills, payload.skill_catalog)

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
        "min_experience": resolved_min_exp,
        "job_level": resolved_job_level,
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
