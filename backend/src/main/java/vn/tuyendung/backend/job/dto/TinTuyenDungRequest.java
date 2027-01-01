package vn.tuyendung.backend.job.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Nội dung tin nháp gửi lên ở M22 (tạo/sửa nháp). Gửi duyệt và các trường bắt buộc khi gửi
 * duyệt thuộc M23; ở đây chỉ kiểm tra dữ liệu khớp cột NOT NULL của bảng.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TinTuyenDungRequest {

    @NotBlank(message = "Vui lòng nhập chức danh tin tuyển dụng.")
    @Size(max = 200, message = "Chức danh tối đa 200 ký tự.")
    private String title;

    @NotBlank(message = "Vui lòng nhập mô tả công việc.")
    private String description;

    @NotBlank(message = "Vui lòng nhập yêu cầu ứng viên.")
    private String requiredSkills;

    @DecimalMin(value = "0.0", message = "Kinh nghiệm tối thiểu không được âm.")
    private BigDecimal minExperience;

    private String jobLevel;

    @NotBlank(message = "Vui lòng nhập địa điểm làm việc.")
    @Size(max = 150, message = "Địa điểm tối đa 150 ký tự.")
    private String location;

    @PositiveOrZero(message = "Lương tối thiểu không được âm.")
    private BigDecimal salaryMin;

    @PositiveOrZero(message = "Lương tối đa không được âm.")
    private BigDecimal salaryMax;

    @NotBlank(message = "Vui lòng chọn hình thức làm việc.")
    private String workType;

    private LocalDate deadline;

    @NotNull(message = "Vui lòng chọn ngành nghề.")
    private Long industryId;

    @Valid
    private List<TinKyNangRequest> skills;
}
