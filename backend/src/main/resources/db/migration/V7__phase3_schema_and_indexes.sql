-- =============================================================================
-- Giai doan 3 (Buoc 3.1) - Bo sung chi muc HNSW cho ho so, rang buoc luong/hoc van,
-- va cot xoa mem deleted_at tren ho_so_ung_vien (phuc vu NFR-06).
-- =============================================================================

-- 1. Partial HNSW index cho vector ho so ung vien (tang toc goi y ung vien cho NTD - M32/FR-23)
CREATE INDEX IF NOT EXISTS idx_embedding_profile_vector_hnsw
    ON embedding USING hnsw (vector vector_cosine_ops)
    WHERE profile_id IS NOT NULL;

-- 2. Rang buoc luong tren tin_tuyen_dung
ALTER TABLE tin_tuyen_dung
    ADD CONSTRAINT chk_tin_tuyen_dung_luong_min CHECK (salary_min IS NULL OR salary_min >= 0),
    ADD CONSTRAINT chk_tin_tuyen_dung_luong_max CHECK (salary_max IS NULL OR salary_max >= 0),
    ADD CONSTRAINT chk_tin_tuyen_dung_luong_range CHECK (salary_max IS NULL OR salary_min IS NULL OR salary_max >= salary_min);

-- 3. Rang buoc ngay tren hoc_van
ALTER TABLE hoc_van
    ADD CONSTRAINT chk_hoc_van_thoi_gian CHECK (start_date IS NULL OR end_date IS NULL OR end_date >= start_date);

-- 4. Xoa mem ho so ung vien (NFR-06)
ALTER TABLE ho_so_ung_vien
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;

