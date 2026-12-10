package vn.tuyendung.backend.candidate.dto;

import vn.tuyendung.backend.candidate.entity.NguonKyNang;

public record SkillResponse(
        Long skillId,
        String name,
        Integer level,
        NguonKyNang source
) {
}
