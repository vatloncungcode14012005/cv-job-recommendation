package vn.tuyendung.backend.candidate.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SkillListRequest(
        @NotNull(message = "Danh sách kỹ năng không được để trống.")
        @Size(max = 50, message = "Tối đa 50 kỹ năng.")
        List<@Valid SkillItemRequest> items
) {
}
