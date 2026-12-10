package vn.tuyendung.backend.job.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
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
import vn.tuyendung.backend.job.dto.PublicJobDetailResponse;
import vn.tuyendung.backend.job.dto.PublicJobListItemResponse;
import vn.tuyendung.backend.job.dto.PublicJobPageResponse;
import vn.tuyendung.backend.job.dto.TinKyNangResponse;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.job.service.PublicJobService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

@WebMvcTest(PublicJobController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class PublicJobControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @MockitoBean
    private PublicJobService publicJobService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void guestCanListJobsWithoutToken() throws Exception {
        when(publicJobService.search(null, null, null, null, null, 0, 20)).thenReturn(page());

        mockMvc.perform(get("/api/v1/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].jobId").value(7))
                .andExpect(jsonPath("$.items[0].title").value("Backend Developer"))
                .andExpect(jsonPath("$.items[0].companyName").value("ACME"))
                .andExpect(jsonPath("$.items[0].skills[0]").value("Java"));
    }

    @Test
    void passesAllFiltersToService() throws Exception {
        when(publicJobService.search("java", 4L, "Ha Noi", "10000000", "FULLTIME", 2, 10))
                .thenReturn(new PublicJobPageResponse(List.of(), 2, 10, 0, 0));

        mockMvc.perform(get("/api/v1/jobs")
                        .param("q", "java")
                        .param("industryId", "4")
                        .param("location", "Ha Noi")
                        .param("salaryMin", "10000000")
                        .param("workType", "FULLTIME")
                        .param("page", "2")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void guestCanReadJobDetailWithoutMatch() throws Exception {
        when(publicJobService.get(7L, null)).thenReturn(detail(null));

        mockMvc.perform(get("/api/v1/jobs/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Backend Developer"))
                .andExpect(jsonPath("$.company.name").value("ACME"))
                .andExpect(jsonPath("$.skills[0].name").value("Java"))
                .andExpect(jsonPath("$.similarJobs[0].jobId").value(8))
                .andExpect(jsonPath("$.match").doesNotExist());
    }

    @Test
    void loggedInCandidateDetailIncludesMatch() throws Exception {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account()));
        when(publicJobService.get(7L, 1L)).thenReturn(detail(new PublicJobDetailResponse.MatchInfo(
                new BigDecimal("82.50"), List.of("Java"), List.of("Docker"))));

        mockMvc.perform(get("/api/v1/jobs/7").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.match.score").value(82.5))
                .andExpect(jsonPath("$.match.matchedSkills[0]").value("Java"))
                .andExpect(jsonPath("$.match.missingSkills[0]").value("Docker"));
    }

    @Test
    void returns404WhenJobIsNotPublic() throws Exception {
        when(publicJobService.get(99L, null)).thenThrow(
                new AuthException(HttpStatus.NOT_FOUND, "TIN_NOT_FOUND", "Không tìm thấy tin tuyển dụng."));

        mockMvc.perform(get("/api/v1/jobs/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("TIN_NOT_FOUND"));
    }

    @Test
    void guestCanFetchSimilarJobs() throws Exception {
        when(publicJobService.getSimilarJobs(7L, 5)).thenReturn(page().items());

        mockMvc.perform(get("/api/v1/jobs/7/similar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].jobId").value(7))
                .andExpect(jsonPath("$[0].title").value("Backend Developer"));
    }

    @Test
    void returns400WhenWorkTypeInvalid() throws Exception {
        when(publicJobService.search(any(), any(), any(), any(), any(), anyInt(), anyInt()))
                .thenThrow(new AuthException(HttpStatus.BAD_REQUEST, "TIN_INVALID_WORK_TYPE",
                        "Hình thức làm việc không hợp lệ."));

        mockMvc.perform(get("/api/v1/jobs").param("workType", "hai-mua"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("TIN_INVALID_WORK_TYPE"));
    }

    private static PublicJobPageResponse page() {
        return new PublicJobPageResponse(
                List.of(new PublicJobListItemResponse(
                        7L,
                        "Backend Developer",
                        "ACME",
                        "https://cdn/acme.png",
                        "Ha Noi",
                        "FULLTIME",
                        new BigDecimal("15000000"),
                        new BigDecimal("25000000"),
                        LocalDate.parse("2026-12-31"),
                        4L,
                        "Công nghệ thông tin",
                        List.of("Java"),
                        OffsetDateTime.parse("2026-12-01T09:00:00+07:00"))),
                0,
                20,
                1,
                1);
    }

    private static PublicJobDetailResponse detail(PublicJobDetailResponse.MatchInfo match) {
        return new PublicJobDetailResponse(
                7L,
                "Backend Developer",
                "Mô tả công việc",
                "Java, Spring Boot",
                new BigDecimal("1"),
                "JUNIOR",
                "Ha Noi",
                new BigDecimal("15000000"),
                new BigDecimal("25000000"),
                "FULLTIME",
                LocalDate.parse("2026-12-31"),
                4L,
                "Công nghệ thông tin",
                new PublicJobDetailResponse.CompanyInfo(
                        3L, "ACME", "https://acme.vn", "1 Đại Cồ Việt", "Công ty phần mềm",
                        "https://cdn/acme.png", "50-100"),
                List.of(new TinKyNangResponse(1L, "Java", 3)),
                OffsetDateTime.parse("2026-12-01T09:00:00+07:00"),
                OffsetDateTime.parse("2026-11-30T08:00:00+07:00"),
                match,
                List.of(new PublicJobListItemResponse(
                        8L,
                        "Frontend Developer",
                        "Beta",
                        null,
                        "Ha Noi",
                        "FULLTIME",
                        new BigDecimal("12000000"),
                        new BigDecimal("20000000"),
                        LocalDate.parse("2026-12-20"),
                        4L,
                        "Công nghệ thông tin",
                        List.of("React"),
                        OffsetDateTime.parse("2026-12-02T09:00:00+07:00"))));
    }

    private static Jwt jwt(String subject, String role) {
        return Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(subject)
                .claim("email", "user@example.com")
                .claim("role", role)
                .build();
    }

    private static TaiKhoan account() {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(1L);
        account.setEmail("user@example.com");
        account.setRole(VaiTroTaiKhoan.CANDIDATE);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        return account;
    }
}
