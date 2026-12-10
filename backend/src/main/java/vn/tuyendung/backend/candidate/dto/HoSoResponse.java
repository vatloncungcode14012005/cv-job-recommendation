package vn.tuyendung.backend.candidate.dto;

import vn.tuyendung.backend.candidate.entity.TrangThaiHoSo;

import java.time.OffsetDateTime;

public record HoSoResponse(
        Long profileId,
        Long accountId,
        String fullName,
        String email,
        String phone,
        String location,
        String desiredPosition,
        Long desiredSalaryMin,
        Long desiredSalaryMax,
        String workType,
        Boolean visibilityFlag,
        TrangThaiHoSo profileStatus,
        OffsetDateTime updatedAt
) {
}
