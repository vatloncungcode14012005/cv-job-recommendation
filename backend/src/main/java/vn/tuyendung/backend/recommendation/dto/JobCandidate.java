package vn.tuyendung.backend.recommendation.dto;

/**
 * Một tin ứng viên thô từ bước truy vấn pgvector Top-30 (M14).
 * {@code similarity} là cosine similarity (1 − cosine distance), càng lớn càng gần hồ sơ.
 */
public record JobCandidate(Long jobId, double similarity) {
}
