package vn.tuyendung.backend.notification.service;

/**
 * M37 — yêu cầu gửi email cho một dòng {@code thong_bao} kênh {@code EMAIL} đang {@code QUEUED}.
 * Phát sau khi transaction đổi trạng thái commit để không giữ transaction trong lúc gọi SMTP.
 */
public record ThongBaoEmailEvent(
        Long notifId,
        String email,
        String title,
        String content
) {
}
