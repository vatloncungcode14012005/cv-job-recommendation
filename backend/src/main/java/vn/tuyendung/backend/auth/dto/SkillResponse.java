package vn.tuyendung.backend.auth.dto;

import vn.tuyendung.backend.auth.entity.NguonKyNang;

public record SkillResponse(
        Long skillId,
        String ten,
        Integer capDo,
        NguonKyNang nguon
) {
}
