package vn.tuyendung.backend.employer.dto;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class HoSoCongTyDTO {

    private Long companyId;

    private Long accountId;

    @NotBlank(message = "Vui lòng nhập tên công ty.")
    @Size(max = 200, message = "Tên công ty tối đa 200 ký tự.")
    private String name;

    @Size(max = 255, message = "Website tối đa 255 ký tự.")
    private String website;

    @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự.")
    private String address;

    private String description;

    @Size(max = 500, message = "Đường dẫn logo tối đa 500 ký tự.")
    private String logoUrl;

    private Long industryId;

    @Size(max = 50, message = "Quy mô công ty tối đa 50 ký tự.")
    private String companySize;

    private Instant createdAt;
    private Instant updatedAt;
}
