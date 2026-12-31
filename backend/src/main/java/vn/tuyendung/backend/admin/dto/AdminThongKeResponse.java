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
        long totalCvs,
        AiTelemetry aiTelemetry
) {

    public AdminThongKeResponse(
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
            long totalCvs) {
        this(
                totalJobs, draftJobs, pendingJobs, approvedJobs, rejectedJobs, closedJobs,
                totalCandidates, activeCandidates, unverifiedCandidates, lockedCandidates,
                totalApplications, submittedApplications, viewedApplications, interviewApplications,
                hiredApplications, rejectedApplications, withdrawnApplications, totalCvs, null);
    }

    /** Thống kê dữ liệu phản hồi, nguồn kỹ năng và kho vector AI (M-A2). */
    public record AiTelemetry(
            long totalFeedbackEvents,
            long viewFeedbackCount,
            long saveFeedbackCount,
            long applyFeedbackCount,
            long skipFeedbackCount,
            long extractedSkillsCount,
            long manualSkillsCount,
            double extractedSkillRatio,
            long profileVectorsCount,
            long jobVectorsCount,
            String modelVersion
    ) {
    }
}
