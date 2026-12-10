package vn.tuyendung.backend.notification.dto;

import java.time.OffsetDateTime;

/**
 * M36 — kết quả đánh dấu đã đọc. Gọi lại trên thông báo đã đọc trả nguyên `readAt` cũ
 * (idempotent) để giao diện bấm nhiều lần không làm sai thời điểm đọc.
 */
public record ThongBaoReadResponse(
        Long notifId,
        OffsetDateTime readAt
) {
}
