package vn.tuyendung.backend.recommendation.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import vn.tuyendung.backend.recommendation.dto.RecommendationRefreshResponse;
import vn.tuyendung.backend.recommendation.dto.RecommendationResponse;
import vn.tuyendung.backend.recommendation.dto.RecommendationStatusResponse;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.recommendation.service.CandidateRecommendationService;

/**
 * M16/FR-21, FR-22, FR-24, UC-10 — gợi ý việc làm, buộc tính lại và xem trạng thái gợi ý.
 */
@RestController
@RequestMapping("/api/v1/candidates/me")
@PreAuthorize("hasRole('CANDIDATE')")
public class RecommendationController {

    private final CandidateRecommendationService candidateRecommendationService;

    public RecommendationController(CandidateRecommendationService candidateRecommendationService) {
        this.candidateRecommendationService = candidateRecommendationService;
    }

    @GetMapping("/recommendations")
    public RecommendationResponse getRecommendations(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(name = "limit", defaultValue = "10") int limit,
            @RequestParam(name = "includeMissingSkills", defaultValue = "true") boolean includeMissingSkills) {
        return candidateRecommendationService.getRecommendations(
                principal.accountId(), limit, includeMissingSkills);
    }

    @PostMapping("/recommendations/refresh")
    public ResponseEntity<RecommendationRefreshResponse> refresh(
            @AuthenticationPrincipal AuthenticatedUser principal) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(candidateRecommendationService.refreshRecommendations(principal.accountId()));
    }

    @GetMapping("/recommendations/status")
    public RecommendationStatusResponse status(
            @AuthenticationPrincipal AuthenticatedUser principal) {
        return candidateRecommendationService.getStatus(principal.accountId());
    }
}
