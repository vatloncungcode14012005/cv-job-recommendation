-- =============================================================================
-- M49 - Seed tai khoan quan tri vien dau tien
-- Mat khau lay tu bien moi truong ADMIN_PASSWORD (xem .env.example), duoc bam
-- bang pgcrypto nen khong luu mat khau tho trong migration/repo.
-- Neu ADMIN_PASSWORD trong hoac ngan hon 8 ky tu thi bo qua, khong tao admin.
-- =============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

DO $do$
DECLARE
    v_email text := lower('${adminEmail}');
    v_password text := trim(both ' ' from $pwd$ ${adminPassword} $pwd$);
BEGIN
    IF v_password IS NULL OR length(v_password) < 8 THEN
        RAISE NOTICE 'Bo qua seed admin: ADMIN_PASSWORD chua dat hoac ngan hon 8 ky tu.';
        RETURN;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM tai_khoan WHERE lower(email) = v_email) THEN
        INSERT INTO tai_khoan (email, password_hash, role, status, consent_at)
        VALUES (
            v_email,
            crypt(v_password, gen_salt('bf', 10)),
            'ADMIN'::vai_tro_tai_khoan,
            'ACTIVE'::trang_thai_tai_khoan,
            now()
        );
        RAISE NOTICE 'Da tao tai khoan admin seed: %', v_email;
    END IF;
END
$do$;
