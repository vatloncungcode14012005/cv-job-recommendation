package vn.tuyendung.backend.auth.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import vn.tuyendung.backend.auth.config.SecurityConfig;
import vn.tuyendung.backend.auth.dto.RecommendationFallbackJobResponse;
import vn.tuyendung.backend.auth.dto.RecommendationItemResponse;
import vn.tuyendung.backend.auth.dto.RecommendationResponse;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.auth.service.CandidateRecommendationService;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

@WebMvcTest(RecommendationController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class RecommendationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @MockitoBean
    private CandidateRecommendationService candidateRecommendationService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @BeforeEach
    void setUpCandidateAuth() {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account(1L, VaiTroTaiKhoan.CANDIDATE)));
    }

    @Test
    void returnsRecommendationsWithDefaultLimit() throws Exception {
        when(candidateRecommendationService.getRecommendations(1L, 10, true)).thenReturn(
                new RecommendationResponse(
                        OffsetDateTime.parse("2026-12-07T10:15:30+07:00"),
                        null,
                        List.of(new RecommendationItemResponse(
                                7L, "Backend Developer", "ACME", new BigDecimal("92.4"),
                                List.of("Java", "Spring"), List.of("Docker"),
                                LocalDate.parse("2026-12-31"))),
                        null,
                        List.of()));

        mockMvc.perform(get("/api/v1/candidates/me/recommendations")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].jobId").value(7))
                .andExpect(jsonPath("$.items[0].title").value("Backend Developer"))
                .andExpect(jsonPath("$.items[0].company").value("ACME"))
                .andExpect(jsonPath("$.items[0].score").value(92.4))
                .andExpect(jsonPath("$.items[0].matchedSkills[0]").value("Java"))
                .andExpect(jsonPath("$.items[0].missingSkills[0]").value("Docker"))
                .andExpect(jsonPath("$.items[0].deadline").value("2026-12-31"))
                .andExpect(jsonPath("$.suggestedSkills").isEmpty());
    }

    @Test
    void returnsProfileNotConfirmedFallback() throws Exception {
        when(candidateRecommendationService.getRecommendations(1L, 10, true)).thenReturn(
                new RecommendationResponse(
                        OffsetDateTime.now(),
                        RecommendationResponse.PROFILE_NOT_CONFIRMED,
                        List.of(),
                        new RecommendationResponse.FallbackItems(
                                List.of(fallbackJob(10L, "Tin mới")),
                                List.of(fallbackJob(11L, "Tin xem nhiều"))),
                        List.of()));

        mockMvc.perform(get("/api/v1/candidates/me/recommendations")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fallback").value("PROFILE_NOT_CONFIRMED"))
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.fallbackItems.latestJobs[0].jobId").value(10))
                .andExpect(jsonPath("$.fallbackItems.mostViewedJobs[0].jobId").value(11));
    }

    @Test
    void returnsNoMatchFallbackWithSuggestedSkills() throws Exception {
        when(candidateRecommendationService.getRecommendations(1L, 10, true)).thenReturn(
                new RecommendationResponse(
                        OffsetDateTime.now(),
                        RecommendationResponse.NO_MATCH,
                        List.of(),
                        new RecommendationResponse.FallbackItems(List.of(fallbackJob(10L, "Tin mới")), null),
                        List.of("Docker", "Kafka")));

        mockMvc.perform(get("/api/v1/candidates/me/recommendations")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fallback").value("NO_MATCH"))
                .andExpect(jsonPath("$.fallbackItems.latestJobs[0].jobId").value(10))
                .andExpect(jsonPath("$.suggestedSkills[0]").value("Docker"));
    }

    @Test
    void passesCustomQueryParameters() throws Exception {
        when(candidateRecommendationService.getRecommendations(1L, 3, false)).thenReturn(
                new RecommendationResponse(OffsetDateTime.now(), null, List.of(), null, List.of()));

        mockMvc.perform(get("/api/v1/candidates/me/recommendations")
                        .param("limit", "3")
                        .param("includeMissingSkills", "false")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk());
    }

    @Test
    void returns400WhenLimitInvalid() throws Exception {
        when(candidateRecommendationService.getRecommendations(1L, 0, true)).thenThrow(
                new AuthException(HttpStatus.BAD_REQUEST, "AUTH_VALIDATION_ERROR",
                        "Số lượng gợi ý phải từ 1 đến 10."));

        mockMvc.perform(get("/api/v1/candidates/me/recommendations")
                        .param("limit", "0")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_VALIDATION_ERROR"));
    }

    @Test
    void returns403ForEmployer() throws Exception {
        when(jwtService.parseAccessToken("employer-token")).thenReturn(jwt("2", "EMPLOYER"));
        when(taiKhoanRepository.findById(2L)).thenReturn(Optional.of(account(2L, VaiTroTaiKhoan.EMPLOYER)));

        mockMvc.perform(get("/api/v1/candidates/me/recommendations")
                        .header("Authorization", "Bearer employer-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
    }

    private static RecommendationFallbackJobResponse fallbackJob(Long jobId, String title) {
        return new RecommendationFallbackJobResponse(
                jobId, title, "ACME", "Ha Noi",
                BigDecimal.valueOf(10_000_000), BigDecimal.valueOf(20_000_000),
                LocalDate.parse("2026-12-31"));
    }

    private static Jwt jwt(String subject, String role) {
        return Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(subject)
                .claim("email", "user@example.com")
                .claim("role", role)
                .build();
    }

    private TaiKhoan account(Long id, VaiTroTaiKhoan role) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(id);
        account.setEmail("user@example.com");
        account.setRole(role);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        return account;
    }
}
