package vn.tuyendung.backend.candidate.dto;

import vn.tuyendung.backend.candidate.entity.TrangThaiHoSo;

public record ProfileConfirmResponse(
        Long profileId,
        TrangThaiHoSo profileStatus,
        boolean hasVector
) {
}
