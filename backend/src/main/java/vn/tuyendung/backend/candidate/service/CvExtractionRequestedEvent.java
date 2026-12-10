package vn.tuyendung.backend.candidate.service;

/**
 * Phát sau khi CV được lưu; listener chạy sau commit để thread bất đồng bộ đọc được bản ghi.
 */
public record CvExtractionRequestedEvent(Long cvId) {
}
