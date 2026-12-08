package vn.tuyendung.backend.auth.service;

/** Phát sau khi tin được duyệt để chạy phân tích tin bất đồng bộ (M27/FR-15). */
public record JobAnalysisRequestedEvent(Long jobId) {
}
