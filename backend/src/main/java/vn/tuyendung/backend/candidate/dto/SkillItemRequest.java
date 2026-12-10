package vn.tuyendung.backend.candidate.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SkillItemRequest(
        @NotBlank(message = "Tên kỹ năng không được để trống.")
        @Size(max = 100, message = "Tên kỹ năng tối đa 100 ký tự.")
        String name,

        @Min(value = 1, message = "Mức độ kỹ năng phải từ 1 đến 5.")
        @Max(value = 5, message = "Mức độ kỹ năng phải từ 1 đến 5.")
        Integer level
) {
}
