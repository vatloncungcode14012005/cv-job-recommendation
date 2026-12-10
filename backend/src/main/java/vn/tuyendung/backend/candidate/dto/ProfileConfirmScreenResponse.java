package vn.tuyendung.backend.candidate.dto;

import vn.tuyendung.backend.candidate.entity.TrangThaiHoSo;
import vn.tuyendung.backend.candidate.entity.TrangThaiTrichXuat;

import java.util.List;

public record ProfileConfirmScreenResponse(
        Long profileId,
        String fullName,
        String desiredPosition,
        String location,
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
