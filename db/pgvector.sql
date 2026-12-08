-- Chạy thủ công sau khi đã cài pgvector cho PostgreSQL 17.
-- Kích hoạt extension trong database tuyen_dung; các bảng do Flyway tạo ở bước sau.

CREATE EXTENSION IF NOT EXISTS vector;
