-- =============================================================================
-- M48 - Khoi tao luoc do CSDL (15 bang, 24 khoa ngoai, ENUM, partial index, HNSW)
-- Nguon: docs/Phan 5 - Chi tiet thiet ke, muc 5.1
-- Yeu cau truoc khi chay: database da bat extension pgvector (CREATE EXTENSION vector).
-- =============================================================================

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'vector') THEN
        RAISE EXCEPTION 'Extension pgvector chua duoc bat trong database nay. Hay chay db/pgvector.sql truoc.';
    END IF;
END
$$;

-- -----------------------------------------------------------------------------
-- 1. Kieu ENUM (Bang 5.18)
-- -----------------------------------------------------------------------------
CREATE TYPE vai_tro_tai_khoan AS ENUM ('CANDIDATE', 'EMPLOYER', 'ADMIN');
CREATE TYPE trang_thai_tai_khoan AS ENUM ('UNVERIFIED', 'ACTIVE', 'LOCKED');
CREATE TYPE trang_thai_ho_so AS ENUM ('NO_CV', 'PENDING_CONFIRM', 'CONFIRMED');
CREATE TYPE trang_thai_trich_xuat AS ENUM ('PENDING', 'DONE', 'FAILED');
CREATE TYPE loai_tep_cv AS ENUM ('PDF', 'DOCX');
CREATE TYPE hinh_thuc_lam_viec AS ENUM ('FULLTIME', 'PARTTIME', 'REMOTE', 'INTERNSHIP');
CREATE TYPE cap_bac_tin AS ENUM ('INTERN', 'JUNIOR', 'MID', 'SENIOR', 'LEAD');
CREATE TYPE trang_thai_tin AS ENUM ('DRAFT', 'PENDING', 'APPROVED', 'REJECTED', 'CLOSED');
CREATE TYPE trang_thai_ung_tuyen AS ENUM ('SUBMITTED', 'VIEWED', 'INTERVIEW', 'REJECTED', 'HIRED', 'WITHDRAWN');
CREATE TYPE nguon_ky_nang AS ENUM ('EXTRACTED', 'MANUAL');
CREATE TYPE hanh_dong_phan_hoi AS ENUM ('VIEW', 'SAVE', 'UNSAVE', 'APPLY', 'SKIP');
CREATE TYPE kenh_thong_bao AS ENUM ('EMAIL', 'IN_APP');
CREATE TYPE trang_thai_thong_bao AS ENUM ('QUEUED', 'SENT', 'FAILED');
CREATE TYPE loai_danh_muc AS ENUM ('INDUSTRY', 'SKILL');

-- -----------------------------------------------------------------------------
-- 2. Bang danh_muc (nhom 4) - phai tao truoc vi duoc tham chieu
-- -----------------------------------------------------------------------------
CREATE TABLE danh_muc (
    category_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    type loai_danh_muc NOT NULL,
    name VARCHAR(150) NOT NULL,
    parent_id BIGINT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    aliases JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_danh_muc_parent FOREIGN KEY (parent_id) REFERENCES danh_muc (category_id) ON DELETE SET NULL
);

-- -----------------------------------------------------------------------------
-- 3. Bang tai_khoan (nhom 1)
-- -----------------------------------------------------------------------------
CREATE TABLE tai_khoan (
    account_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role vai_tro_tai_khoan NOT NULL,
    status trang_thai_tai_khoan NOT NULL DEFAULT 'UNVERIFIED',
    verify_token VARCHAR(64),
    reset_token VARCHAR(64),
    reset_expires_at TIMESTAMPTZ,
    last_login_at TIMESTAMPTZ,
    consent_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_tai_khoan_email UNIQUE (email),
    CONSTRAINT chk_tai_khoan_password_hash CHECK (char_length(password_hash) >= 20)
);

-- -----------------------------------------------------------------------------
-- 4. Bang ho_so_ung_vien (nhom 1)
-- -----------------------------------------------------------------------------
CREATE TABLE ho_so_ung_vien (
    profile_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id BIGINT NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    phone VARCHAR(20),
    location VARCHAR(150),
    desired_position VARCHAR(150),
    desired_salary_min NUMERIC(12, 0),
    desired_salary_max NUMERIC(12, 0),
    work_type hinh_thuc_lam_viec,
    visibility_flag BOOLEAN NOT NULL DEFAULT TRUE,
    profile_status trang_thai_ho_so NOT NULL DEFAULT 'NO_CV',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_ho_so_ung_vien_account UNIQUE (account_id),
    CONSTRAINT fk_ho_so_ung_vien_account FOREIGN KEY (account_id) REFERENCES tai_khoan (account_id) ON DELETE CASCADE,
    CONSTRAINT chk_ho_so_luong_min CHECK (desired_salary_min IS NULL OR desired_salary_min >= 0),
    CONSTRAINT chk_ho_so_luong_max CHECK (desired_salary_max IS NULL OR desired_salary_min IS NULL OR desired_salary_max >= desired_salary_min)
);

-- -----------------------------------------------------------------------------
-- 5. Bang ho_so_cong_ty (nhom 2)
-- -----------------------------------------------------------------------------
CREATE TABLE ho_so_cong_ty (
    company_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id BIGINT NOT NULL,
    name VARCHAR(200) NOT NULL,
    website VARCHAR(255),
    address VARCHAR(255),
    description TEXT,
    logo_url VARCHAR(500),
    industry_id BIGINT,
    company_size VARCHAR(50),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_ho_so_cong_ty_account UNIQUE (account_id),
    CONSTRAINT fk_ho_so_cong_ty_account FOREIGN KEY (account_id) REFERENCES tai_khoan (account_id) ON DELETE CASCADE,
    CONSTRAINT fk_ho_so_cong_ty_industry FOREIGN KEY (industry_id) REFERENCES danh_muc (category_id) ON DELETE SET NULL
);

-- -----------------------------------------------------------------------------
-- 6. Bang cv (nhom 1)
-- -----------------------------------------------------------------------------
CREATE TABLE cv (
    cv_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    profile_id BIGINT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_path VARCHAR(500) NOT NULL,
    file_type loai_tep_cv NOT NULL,
    file_size_kb INT NOT NULL,
    uploaded_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    extraction_status trang_thai_trich_xuat NOT NULL DEFAULT 'PENDING',
    extracted_text TEXT,
    checksum VARCHAR(64),
    deleted_at TIMESTAMPTZ,
    file_purged_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_cv_profile FOREIGN KEY (profile_id) REFERENCES ho_so_ung_vien (profile_id) ON DELETE CASCADE,
    CONSTRAINT chk_cv_file_type CHECK (file_type IN ('PDF', 'DOCX')),
    CONSTRAINT chk_cv_file_size CHECK (file_size_kb >= 1 AND file_size_kb <= 5120)
);

CREATE UNIQUE INDEX uq_cv_primary_active ON cv (profile_id) WHERE is_primary AND deleted_at IS NULL;
CREATE INDEX idx_cv_profile_active ON cv (profile_id) WHERE deleted_at IS NULL;

-- -----------------------------------------------------------------------------
-- 7. Bang ky_nang_ung_vien (nhom 1)
-- -----------------------------------------------------------------------------
CREATE TABLE ky_nang_ung_vien (
    skill_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    profile_id BIGINT NOT NULL,
    skill_name VARCHAR(100) NOT NULL,
    level SMALLINT,
    source nguon_ky_nang NOT NULL,
    category_id BIGINT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_ky_nang_ung_vien_profile FOREIGN KEY (profile_id) REFERENCES ho_so_ung_vien (profile_id) ON DELETE CASCADE,
    CONSTRAINT fk_ky_nang_ung_vien_category FOREIGN KEY (category_id) REFERENCES danh_muc (category_id) ON DELETE SET NULL,
    CONSTRAINT uq_ky_nang_ung_vien UNIQUE (profile_id, skill_name),
    CONSTRAINT chk_ky_nang_ung_vien_level CHECK (level IS NULL OR (level >= 1 AND level <= 5))
);

-- -----------------------------------------------------------------------------
-- 8. Bang kinh_nghiem (nhom 1)
-- -----------------------------------------------------------------------------
CREATE TABLE kinh_nghiem (
    exp_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    profile_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    company VARCHAR(150) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE,
    description TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_kinh_nghiem_profile FOREIGN KEY (profile_id) REFERENCES ho_so_ung_vien (profile_id) ON DELETE CASCADE,
    CONSTRAINT chk_kinh_nghiem_thoi_gian CHECK (end_date IS NULL OR end_date >= start_date)
);

-- -----------------------------------------------------------------------------
-- 9. Bang hoc_van (nhom 1)
-- -----------------------------------------------------------------------------
CREATE TABLE hoc_van (
    edu_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    profile_id BIGINT NOT NULL,
    school VARCHAR(200) NOT NULL,
    major VARCHAR(150),
    degree VARCHAR(100),
    start_date DATE,
    end_date DATE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_hoc_van_profile FOREIGN KEY (profile_id) REFERENCES ho_so_ung_vien (profile_id) ON DELETE CASCADE
);

-- -----------------------------------------------------------------------------
-- 10. Bang tin_tuyen_dung (nhom 2)
-- -----------------------------------------------------------------------------
CREATE TABLE tin_tuyen_dung (
    job_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    company_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    required_skills TEXT,
    min_experience NUMERIC(3, 1),
    job_level cap_bac_tin,
    location VARCHAR(150) NOT NULL,
    salary_min NUMERIC(12, 0),
    salary_max NUMERIC(12, 0),
    work_type hinh_thuc_lam_viec NOT NULL,
    deadline DATE,
    status trang_thai_tin NOT NULL DEFAULT 'DRAFT',
    reject_reason TEXT,
    submitted_at TIMESTAMPTZ,
    approved_at TIMESTAMPTZ,
    industry_id BIGINT NOT NULL,
    view_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_tin_tuyen_dung_company FOREIGN KEY (company_id) REFERENCES ho_so_cong_ty (company_id) ON DELETE RESTRICT,
    CONSTRAINT fk_tin_tuyen_dung_industry FOREIGN KEY (industry_id) REFERENCES danh_muc (category_id) ON DELETE RESTRICT,
    CONSTRAINT chk_tin_tuyen_dung_kinh_nghiem CHECK (min_experience IS NULL OR min_experience >= 0),
    CONSTRAINT chk_tin_tuyen_dung_tu_choi CHECK (status <> 'REJECTED' OR reject_reason IS NOT NULL)
);

CREATE INDEX idx_tin_tuyen_dung_company_status ON tin_tuyen_dung (company_id, status);
CREATE INDEX idx_tin_tuyen_dung_status_deadline ON tin_tuyen_dung (status, deadline);
CREATE INDEX idx_tin_tuyen_dung_industry_status_deadline ON tin_tuyen_dung (industry_id, status, deadline);

-- -----------------------------------------------------------------------------
-- 11. Bang tin_ky_nang (bang noi nhom 2)
-- -----------------------------------------------------------------------------
CREATE TABLE tin_ky_nang (
    job_id BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    weight SMALLINT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_tin_ky_nang PRIMARY KEY (job_id, category_id),
    CONSTRAINT fk_tin_ky_nang_job FOREIGN KEY (job_id) REFERENCES tin_tuyen_dung (job_id) ON DELETE CASCADE,
    CONSTRAINT fk_tin_ky_nang_category FOREIGN KEY (category_id) REFERENCES danh_muc (category_id) ON DELETE RESTRICT,
    CONSTRAINT chk_tin_ky_nang_weight CHECK (weight IS NULL OR (weight >= 1 AND weight <= 3))
);

-- -----------------------------------------------------------------------------
-- 12. Bang ho_so_ung_tuyen (nhom 2)
-- -----------------------------------------------------------------------------
CREATE TABLE ho_so_ung_tuyen (
    application_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    job_id BIGINT NOT NULL,
    profile_id BIGINT NOT NULL,
    cv_id BIGINT NOT NULL,
    cover_letter TEXT,
    status trang_thai_ung_tuyen NOT NULL DEFAULT 'SUBMITTED',
    note TEXT,
    applied_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    match_score NUMERIC(5, 2),
    matched_skills JSONB,
    missing_skills JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_ho_so_ung_tuyen_job FOREIGN KEY (job_id) REFERENCES tin_tuyen_dung (job_id) ON DELETE RESTRICT,
    CONSTRAINT fk_ho_so_ung_tuyen_profile FOREIGN KEY (profile_id) REFERENCES ho_so_ung_vien (profile_id) ON DELETE RESTRICT,
    CONSTRAINT fk_ho_so_ung_tuyen_cv FOREIGN KEY (cv_id) REFERENCES cv (cv_id) ON DELETE RESTRICT,
    CONSTRAINT chk_ho_so_ung_tuyen_diem CHECK (match_score IS NULL OR (match_score >= 0 AND match_score <= 100))
);

CREATE UNIQUE INDEX uq_ho_so_ung_tuyen_active ON ho_so_ung_tuyen (job_id, profile_id) WHERE status <> 'WITHDRAWN';
CREATE INDEX idx_ho_so_ung_tuyen_job_status ON ho_so_ung_tuyen (job_id, status);
CREATE INDEX idx_ho_so_ung_tuyen_job_score ON ho_so_ung_tuyen (job_id, match_score DESC);

-- -----------------------------------------------------------------------------
-- 13. Bang embedding (nhom 3)
-- -----------------------------------------------------------------------------
CREATE TABLE embedding (
    embedding_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    profile_id BIGINT,
    job_id BIGINT,
    model_name VARCHAR(100) NOT NULL DEFAULT 'paraphrase-multilingual-MiniLM-L12-v2',
    dimension INT NOT NULL DEFAULT 384,
    vector vector(384) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_embedding_profile UNIQUE (profile_id),
    CONSTRAINT uq_embedding_job UNIQUE (job_id),
    CONSTRAINT fk_embedding_profile FOREIGN KEY (profile_id) REFERENCES ho_so_ung_vien (profile_id) ON DELETE CASCADE,
    CONSTRAINT fk_embedding_job FOREIGN KEY (job_id) REFERENCES tin_tuyen_dung (job_id) ON DELETE CASCADE,
    CONSTRAINT chk_embedding_chu_the CHECK ((profile_id IS NOT NULL) <> (job_id IS NOT NULL))
);

CREATE INDEX idx_embedding_vector_hnsw ON embedding USING hnsw (vector vector_cosine_ops) WHERE job_id IS NOT NULL;

-- -----------------------------------------------------------------------------
-- 14. Bang ket_qua_goi_y (nhom 3)
-- -----------------------------------------------------------------------------
CREATE TABLE ket_qua_goi_y (
    rec_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    profile_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    score NUMERIC(5, 2) NOT NULL,
    matched_skills JSONB,
    missing_skills JSONB,
    model_version VARCHAR(50) NOT NULL,
    expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_ket_qua_goi_y_profile FOREIGN KEY (profile_id) REFERENCES ho_so_ung_vien (profile_id) ON DELETE CASCADE,
    CONSTRAINT fk_ket_qua_goi_y_job FOREIGN KEY (job_id) REFERENCES tin_tuyen_dung (job_id) ON DELETE CASCADE,
    CONSTRAINT uq_ket_qua_goi_y UNIQUE (profile_id, job_id),
    CONSTRAINT chk_ket_qua_goi_y_diem CHECK (score >= 0 AND score <= 100)
);

-- -----------------------------------------------------------------------------
-- 15. Bang phan_hoi (nhom 3)
-- -----------------------------------------------------------------------------
CREATE TABLE phan_hoi (
    feedback_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    profile_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    action hanh_dong_phan_hoi NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_phan_hoi_profile FOREIGN KEY (profile_id) REFERENCES ho_so_ung_vien (profile_id) ON DELETE CASCADE,
    CONSTRAINT fk_phan_hoi_job FOREIGN KEY (job_id) REFERENCES tin_tuyen_dung (job_id) ON DELETE CASCADE
);

CREATE INDEX idx_phan_hoi_profile_created ON phan_hoi (profile_id, created_at);
CREATE INDEX idx_phan_hoi_profile_job_created ON phan_hoi (profile_id, job_id, created_at DESC);

-- -----------------------------------------------------------------------------
-- 16. Bang thong_bao (nhom 4)
-- -----------------------------------------------------------------------------
CREATE TABLE thong_bao (
    notif_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id BIGINT NOT NULL,
    application_id BIGINT,
    channel kenh_thong_bao NOT NULL,
    title VARCHAR(200) NOT NULL,
    content TEXT NOT NULL,
    status trang_thai_thong_bao NOT NULL DEFAULT 'QUEUED',
    sent_at TIMESTAMPTZ,
    read_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_thong_bao_account FOREIGN KEY (account_id) REFERENCES tai_khoan (account_id) ON DELETE CASCADE,
    CONSTRAINT fk_thong_bao_application FOREIGN KEY (application_id) REFERENCES ho_so_ung_tuyen (application_id) ON DELETE SET NULL
);

-- -----------------------------------------------------------------------------
-- 17. Trigger chan chuyen trang thai ho so ung tuyen sai (Bang 5.20)
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION kiem_tra_chuyen_trang_thai_ung_tuyen()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.status = OLD.status THEN
        RAISE EXCEPTION 'INVALID_TRANSITION: % -> %', OLD.status, NEW.status;
    END IF;

    IF NOT (
        (OLD.status = 'SUBMITTED' AND NEW.status IN ('VIEWED', 'REJECTED', 'WITHDRAWN')) OR
        (OLD.status = 'VIEWED' AND NEW.status IN ('INTERVIEW', 'REJECTED', 'WITHDRAWN')) OR
        (OLD.status = 'INTERVIEW' AND NEW.status IN ('HIRED', 'REJECTED', 'WITHDRAWN'))
    ) THEN
        RAISE EXCEPTION 'INVALID_TRANSITION: % -> %', OLD.status, NEW.status;
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_ho_so_ung_tuyen_trang_thai
BEFORE UPDATE OF status ON ho_so_ung_tuyen
FOR EACH ROW
EXECUTE FUNCTION kiem_tra_chuyen_trang_thai_ung_tuyen();
