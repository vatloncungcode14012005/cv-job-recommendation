package vn.tuyendung.backend.auth.dto;

import vn.tuyendung.backend.auth.entity.TrangThaiHoSo;

import java.time.OffsetDateTime;

public record HoSoResponse(
        Long profileId,
        Long accountId,
        String fullName,
        String email,
        String phone,
        String location,
        String desiredPosition,
        String diaDiemMongMuon,
        Long luongMin,
        Long luongMax,
        String workType,
        String hinhThucLamMoTa,
        String noiQuanHe,
        Boolean visibilityFlag,
        TrangThaiHoSo profileStatus,
        OffsetDateTime updatedAt
) {
}
