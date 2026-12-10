package vn.tuyendung.backend.candidate.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ExperienceListRequest(
        @NotNull(message = "Danh sách kinh nghiệm không được để trống.")
        @Size(max = 30, message = "Tối đa 30 mục kinh nghiệm.")
        List<@Valid ExperienceItemRequest> items
) {
}
