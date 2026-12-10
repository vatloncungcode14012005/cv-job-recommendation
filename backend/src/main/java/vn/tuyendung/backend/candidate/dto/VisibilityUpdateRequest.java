package vn.tuyendung.backend.candidate.dto;

import jakarta.validation.constraints.NotNull;

public record VisibilityUpdateRequest(
        @NotNull(message = "Vui lòng chọn trạng thái hiển thị hồ sơ.")
        Boolean visibilityFlag
) {
}
