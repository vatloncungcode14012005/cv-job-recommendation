package vn.tuyendung.backend.candidate.dto;

import jakarta.validation.constraints.NotNull;

/**
 * M18/QT-07 bước 2 — ứng viên chọn CV và có thể kèm thư giới thiệu khi ứng tuyển.
 */
public record UngTuyenRequest(
        @NotNull(message = "Vui lòng chọn tin tuyển dụng để ứng tuyển.")
        Long jobId,

        @NotNull(message = "Vui lòng chọn CV để ứng tuyển.")
        Long cvId,

        String coverLetter
) {
}
