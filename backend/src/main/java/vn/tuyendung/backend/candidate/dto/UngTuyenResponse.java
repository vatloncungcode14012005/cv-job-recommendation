package vn.tuyendung.backend.candidate.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;

/**
 * M18/QT-07 bước 3 — hồ sơ ứng tuyển vừa nộp kèm snapshot điểm và kỹ năng khớp/thiếu
 * tại thời điểm nộp. Snapshot là {@code null}/rỗng khi ứng viên chưa từng được chấm
 * điểm cho tin này.
 */
public record UngTuyenResponse(
        Long applicationId,
        Long jobId,
        Long cvId,
        String coverLetter,
        TrangThaiUngTuyen status,
        OffsetDateTime appliedAt,
        BigDecimal matchScore,
        List<String> matchedSkills,
        List<String> missingSkills
) {
}
