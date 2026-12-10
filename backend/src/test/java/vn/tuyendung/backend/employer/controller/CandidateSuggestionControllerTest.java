package vn.tuyendung.backend.employer.controller;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import vn.tuyendung.backend.candidate.dto.EducationResponse;
import vn.tuyendung.backend.candidate.dto.ExperienceResponse;
import vn.tuyendung.backend.employer.dto.RecommendedCandidateDetailResponse;
import vn.tuyendung.backend.employer.dto.RecommendedCandidateItemResponse;
import vn.tuyendung.backend.employer.dto.RecommendedCandidateResponse;
import vn.tuyendung.backend.candidate.dto.SkillResponse;
import vn.tuyendung.backend.common.entity.HinhThucLamViec;
import vn.tuyendung.backend.candidate.entity.NguonKyNang;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.employer.service.EmployerCandidateRecommendationService;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

@WebMvcTest(CandidateSuggestionController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class CandidateSuggestionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @MockitoBean
    private EmployerCandidateRecommendationService service;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @BeforeEach
    void setUpEmployerAuth() {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "EMPLOYER"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account(1L, VaiTroTaiKhoan.EMPLOYER)));
    }

    @Test
    void listsRecommendedCandidates() throws Exception {
        when(service.list(eq(1L), eq(5L), anyInt(), anyBoolean())).thenReturn(new RecommendedCandidateResponse(
                List.of(new RecommendedCandidateItemResponse(
                        10L, "Nguyễn A", "Backend", "Hà Nội", new BigDecimal("92.0"),
                        List.of("Java"), List.of("Docker")))));

        mockMvc.perform(get("/api/v1/employers/me/jobs/5/suggestions")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].profileId").value(10))
                .andExpect(jsonPath("$.items[0].fullName").value("Nguyễn A"))
                .andExpect(jsonPath("$.items[0].matchScore").value(92.0))
                .andExpect(jsonPath("$.items[0].matchedSkills[0]").value("Java"));
    }

    @Test
    void passesLimitAndMissingSkillsFlag() throws Exception {
        when(service.list(eq(1L), eq(5L), eq(3), eq(false)))
                .thenReturn(new RecommendedCandidateResponse(List.of()));

        mockMvc.perform(get("/api/v1/employers/me/jobs/5/suggestions")
                        .param("limit", "3")
                        .param("includeMissingSkills", "false")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void returns404WhenJobNotFound() throws Exception {
        when(service.list(eq(1L), eq(5L), anyInt(), anyBoolean()))
                .thenThrow(new AuthException(HttpStatus.NOT_FOUND, "TIN_NOT_FOUND", "Không tìm thấy tin."));

        mockMvc.perform(get("/api/v1/employers/me/jobs/5/suggestions")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("TIN_NOT_FOUND"));
    }

    @Test
    void returns409WhenJobNotApproved() throws Exception {
        when(service.list(eq(1L), eq(5L), anyInt(), anyBoolean()))
                .thenThrow(new AuthException(HttpStatus.CONFLICT, "TIN_NOT_APPROVED", "Tin chưa duyệt."));

        mockMvc.perform(get("/api/v1/employers/me/jobs/5/suggestions")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("TIN_NOT_APPROVED"));
    }

    @Test
    void returns403ForCandidate() throws Exception {
        when(jwtService.parseAccessToken("candidate-token")).thenReturn(jwt("2", "CANDIDATE"));
        when(taiKhoanRepository.findById(2L)).thenReturn(Optional.of(account(2L, VaiTroTaiKhoan.CANDIDATE)));

        mockMvc.perform(get("/api/v1/employers/me/jobs/5/suggestions")
                        .header("Authorization", "Bearer candidate-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void returnsCandidateDetail() throws Exception {
        when(service.detail(1L, 5L, 10L)).thenReturn(new RecommendedCandidateDetailResponse(
                5L, 10L, "Nguyễn A", "a@example.com", "0909000000", "Hà Nội", "Backend",
                20_000_000L, 30_000_000L, HinhThucLamViec.FULLTIME,
                new RecommendedCandidateDetailResponse.CvInfo(
                        100L, "cv.pdf", "PDF", 120,
                        OffsetDateTime.parse("2026-12-01T09:00:00+07:00"), "DONE", true),
                List.of(new SkillResponse(1L, "Java", 3, NguonKyNang.MANUAL)),
                List.of(new ExperienceResponse(2L, "Backend Dev", "ACME",
                        LocalDate.of(2018, 1, 1), LocalDate.of(2023, 1, 1), "Mô tả")),
                List.of(new EducationResponse(3L, "ĐHBK", "CNTT", "Kỹ sư",
                        LocalDate.of(2014, 9, 1), LocalDate.of(2018, 6, 1)))));

        mockMvc.perform(get("/api/v1/employers/me/jobs/5/suggestions/10")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileId").value(10))
                .andExpect(jsonPath("$.email").value("a@example.com"))
                .andExpect(jsonPath("$.cv.fileName").value("cv.pdf"))
                .andExpect(jsonPath("$.cv.fileAvailable").value(true))
                .andExpect(jsonPath("$.skills[0].name").value("Java"))
                .andExpect(jsonPath("$.experiences[0].title").value("Backend Dev"));
    }

    @Test
    void returnsCandidateDetailByProfile() throws Exception {
        when(service.detailByProfile(1L, 10L)).thenReturn(new RecommendedCandidateDetailResponse(
                null, 10L, "Nguyễn A", "a@example.com", "0909000000", "Hà Nội", "Backend",
                20_000_000L, 30_000_000L, HinhThucLamViec.FULLTIME,
                new RecommendedCandidateDetailResponse.CvInfo(
                        100L, "cv.pdf", "PDF", 120,
                        OffsetDateTime.parse("2026-12-01T09:00:00+07:00"), "DONE", true),
                List.of(), List.of(), List.of()));

        mockMvc.perform(get("/api/v1/employers/me/candidates/10")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileId").value(10))
                .andExpect(jsonPath("$.cv.fileAvailable").value(true));
    }

    @Test
    void returns404WhenCandidateNotFound() throws Exception {
        when(service.detail(1L, 5L, 10L))
                .thenThrow(new AuthException(HttpStatus.NOT_FOUND, "UNG_VIEN_NOT_FOUND",
                        "Không tìm thấy hồ sơ ứng viên."));

        mockMvc.perform(get("/api/v1/employers/me/jobs/5/suggestions/10")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("UNG_VIEN_NOT_FOUND"));
    }

    @Test
    void downloadsCandidateCv() throws Exception {
        when(service.cvFile(1L, 5L, 10L)).thenReturn(
                new EmployerCandidateRecommendationService.CvFile(
                        new byte[] {1, 2, 3}, "cv.pdf", "application/pdf"));

        mockMvc.perform(get("/api/v1/employers/me/jobs/5/suggestions/10/cv")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("cv.pdf")))
                .andExpect(content().bytes(new byte[] {1, 2, 3}));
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
