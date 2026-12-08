package vn.tuyendung.backend.auth.dto;

import vn.tuyendung.backend.auth.entity.TrangThaiHoSo;
import vn.tuyendung.backend.auth.entity.TrangThaiTrichXuat;

import java.util.List;

public record ProfileConfirmScreenResponse(
        Long profileId,
        String hoTen,
        String viTriMongMuon,
        String diaDiem,
        TrangThaiHoSo profileStatus,
        Long primaryCvId,
        String primaryCvName,
        TrangThaiTrichXuat primaryCvExtractionStatus,
        List<SkillResponse> skills,
        List<ExperienceResponse> experiences,
        List<EducationResponse> educations,
        boolean hasVector
) {
}
