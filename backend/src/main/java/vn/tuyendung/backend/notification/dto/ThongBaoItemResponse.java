package vn.tuyendung.backend.notification.dto;

import java.time.OffsetDateTime;

/**
 * M36/M-06 — một thông báo trong hệ thống của người dùng. `applicationId`/`jobId` cho giao diện
 * biết bấm vào thì mở M-05 (hồ sơ đã nộp) hay M-02 (chi tiết tin); `unread` để hiện chấm xanh.
 */
public record ThongBaoItemResponse(
        Long notifId,
        Long applicationId,
        Long jobId,
        String title,
        String content,
        OffsetDateTime createdAt,
        OffsetDateTime readAt,
        boolean unread
) {
}
