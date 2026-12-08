package vn.tuyendung.backend.auth.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import vn.tuyendung.backend.auth.dto.RecommendationResponse;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.auth.service.CandidateRecommendationService;

/**
 * M16/FR-21, FR-22, UC-10 — gợi ý việc làm cho ứng viên đã đăng nhập.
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
}
