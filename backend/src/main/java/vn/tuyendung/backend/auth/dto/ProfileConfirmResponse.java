package vn.tuyendung.backend.auth.dto;

import vn.tuyendung.backend.auth.entity.TrangThaiHoSo;

public record ProfileConfirmResponse(
        Long profileId,
        TrangThaiHoSo profileStatus,
        boolean hasVector
) {
}
