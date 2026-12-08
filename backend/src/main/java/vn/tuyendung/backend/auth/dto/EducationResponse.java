package vn.tuyendung.backend.auth.dto;

import java.time.LocalDate;

public record EducationResponse(
        Long eduId,
        String truong,
        String nganh,
        String bang,
        LocalDate ngayBatDau,
        LocalDate ngayKetThuc
) {
}
