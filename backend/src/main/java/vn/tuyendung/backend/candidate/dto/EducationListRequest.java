package vn.tuyendung.backend.candidate.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record EducationListRequest(
        @NotNull(message = "Danh sách học vấn không được để trống.")
        @Size(max = 20, message = "Tối đa 20 mục học vấn.")
        List<@Valid EducationItemRequest> items
) {
}
