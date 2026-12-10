package vn.tuyendung.backend.candidate.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Yêu cầu ứng tuyển qua {@code POST /api/v1/jobs/{jobId}/apply} (Phần 5 §5.3.5.4).
 */
public record ApplyJobRequest(
        @NotNull(message = "Vui lòng chọn CV để ứng tuyển.")
        Long cvId,

        @Size(max = 5000, message = "Thư giới thiệu tối đa 5000 ký tự.")
        String coverLetter
) {
}

