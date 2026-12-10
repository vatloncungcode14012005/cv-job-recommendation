package vn.tuyendung.backend.admin.dto;

/**
 * M40 — thống kê cơ bản cho quản trị viên (M-A2, QT-14 bước 4), trả từ {@code GET /api/v1/admin/stats}.
 */
public record AdminThongKeResponse(
        long totalJobs,
        long draftJobs,
        long pendingJobs,
        long approvedJobs,
        long rejectedJobs,
        long closedJobs,
        long totalCandidates,
        long activeCandidates,
        long unverifiedCandidates,
        long lockedCandidates,
        long totalApplications,
        long submittedApplications,
        long viewedApplications,
        long interviewApplications,
        long hiredApplications,
        long rejectedApplications,
        long withdrawnApplications,
        long totalCvs
) {
}
