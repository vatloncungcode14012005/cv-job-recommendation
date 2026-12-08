package vn.tuyendung.backend.auth.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Một kỹ năng chọn từ danh mục cho tin. {@code categoryId} phải trỏ tới
 * {@code danh_muc.type = 'SKILL'}; {@code weight} 1–3 như check constraint {@code chk_tin_ky_nang_weight}.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TinKyNangRequest {

    @NotNull(message = "Vui lòng chọn kỹ năng từ danh mục.")
    private Long categoryId;

    @Min(value = 1, message = "Trọng số kỹ năng từ 1 đến 3.")
    @Max(value = 3, message = "Trọng số kỹ năng từ 1 đến 3.")
    private Integer weight;
}
