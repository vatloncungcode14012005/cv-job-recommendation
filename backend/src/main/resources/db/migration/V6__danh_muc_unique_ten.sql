-- M39 — ràng buộc tên danh mục duy nhất theo loại (không phân biệt hoa/thường).
-- Trước đây API trả 409 DANH_MUC_NAME_DUPLICATE nhưng CSDL không có ràng buộc nào,
-- nên dữ liệu trùng tên vẫn lọt vào (phát hiện khi verify API thật trên PostgreSQL 17).
CREATE UNIQUE INDEX uq_danh_muc_type_ten
    ON danh_muc (type, lower(name));
