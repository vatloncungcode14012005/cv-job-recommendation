package vn.tuyendung.backend.auth.dto;

import java.time.LocalDate;

public record ExperienceResponse(
        Long expId,
        String chucDanh,
        String congTy,
        LocalDate ngayBatDau,
        LocalDate ngayKetThuc,
        String moTa
) {
}
