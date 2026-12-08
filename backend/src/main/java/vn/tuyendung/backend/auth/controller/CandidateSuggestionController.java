package vn.tuyendung.backend.auth.controller;

import java.nio.charset.StandardCharsets;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import vn.tuyendung.backend.auth.dto.RecommendedCandidateDetailResponse;
import vn.tuyendung.backend.auth.dto.RecommendedCandidateResponse;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.auth.service.EmployerCandidateRecommendationService;

/**
 * M32/M33, FR-23, QT-11 (M-N3) — nhà tuyển dụng xem ứng viên gợi ý cho tin đã duyệt của mình,
 * kèm điểm phù hợp và kỹ năng khớp/thiếu; mở chi tiết hồ sơ/CV của một ứng viên. Chỉ gồm ứng
 * viên đang bật hiển thị (BR-05).
 */
@RestController
@RequestMapping("/api/v1/employers/me/jobs")
@PreAuthorize("hasRole('EMPLOYER')")
public class CandidateSuggestionController {

    private final EmployerCandidateRecommendationService service;

    public CandidateSuggestionController(EmployerCandidateRecommendationService service) {
        this.service = service;
    }

    @GetMapping("/{jobId}/recommended-candidates")
    public RecommendedCandidateResponse danhSachUngVienGoiY(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long jobId,
            @RequestParam(name = "limit", defaultValue = "10") int limit,
            @RequestParam(name = "includeMissingSkills", defaultValue = "true") boolean includeMissingSkills) {
        return service.list(principal.accountId(), jobId, limit, includeMissingSkills);
    }

    /** M33 — chi tiết hồ sơ một ứng viên gợi ý (BR-05). */
    @GetMapping("/{jobId}/recommended-candidates/{profileId}")
    public RecommendedCandidateDetailResponse chiTietUngVienGoiY(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long jobId,
            @PathVariable Long profileId) {
        return service.detail(principal.accountId(), jobId, profileId);
    }

    /** M33 — tải CV của ứng viên gợi ý (BR-05). */
    @GetMapping("/{jobId}/recommended-candidates/{profileId}/cv")
    public ResponseEntity<byte[]> taiCvUngVienGoiY(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long jobId,
            @PathVariable Long profileId) {
        EmployerCandidateRecommendationService.CvFile file =
                service.cvFile(principal.accountId(), jobId, profileId);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.data());
    }
}
