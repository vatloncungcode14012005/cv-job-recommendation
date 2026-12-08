package vn.tuyendung.backend.auth.dto;

import java.util.List;

/**
 * M32/FR-23 — danh sách ứng viên gợi ý cho một tin, sắp giảm dần theo điểm phù hợp.
 */
public record RecommendedCandidateResponse(List<RecommendedCandidateItemResponse> items) {
}
