-- =============================================================================
-- M1 - Bo sung truong het han token xac thuc email
-- =============================================================================

ALTER TABLE tai_khoan ADD COLUMN verify_expires_at TIMESTAMPTZ;

CREATE UNIQUE INDEX uq_tai_khoan_email_lower ON tai_khoan (lower(email));
