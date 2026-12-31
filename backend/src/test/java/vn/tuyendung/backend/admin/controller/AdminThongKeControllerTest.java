package vn.tuyendung.backend.admin.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import vn.tuyendung.backend.auth.config.SecurityConfig;
import vn.tuyendung.backend.admin.dto.AdminThongKeResponse;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.admin.service.AdminThongKeService;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

@WebMvcTest(AdminThongKeController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class AdminThongKeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @MockitoBean
    private AdminThongKeService adminThongKeService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void adminGetsStatistics200() throws Exception {
        authenticateAsAdmin();
        when(adminThongKeService.thongKe()).thenReturn(new AdminThongKeResponse(
                200L, 50L, 30L, 100L, 10L, 10L,
                400L, 350L, 40L, 10L,
                100L, 50L, 30L, 10L, 5L, 3L, 2L,
                80L,
                new AdminThongKeResponse.AiTelemetry(
                        190L, 120L, 35L, 20L, 15L,
                        150L, 50L, 75.0,
                        42L, 88L, "paraphrase-multilingual-MiniLM-L12-v2")
        ));

        mockMvc.perform(get("/api/v1/admin/stats")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalJobs").value(200))
                .andExpect(jsonPath("$.totalCandidates").value(400))
                .andExpect(jsonPath("$.totalApplications").value(100))
                .andExpect(jsonPath("$.totalCvs").value(80))
                .andExpect(jsonPath("$.aiTelemetry.totalFeedbackEvents").value(190))
                .andExpect(jsonPath("$.aiTelemetry.extractedSkillRatio").value(75.0))
                .andExpect(jsonPath("$.aiTelemetry.profileVectorsCount").value(42))
                .andExpect(jsonPath("$.aiTelemetry.jobVectorsCount").value(88))
                .andExpect(jsonPath("$.aiTelemetry.modelVersion").value("paraphrase-multilingual-MiniLM-L12-v2"));
    }

    @Test
    void employerForbidden() throws Exception {
        authenticateAs(VaiTroTaiKhoan.EMPLOYER);

        mockMvc.perform(get("/api/v1/admin/stats")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void candidateForbidden() throws Exception {
        authenticateAs(VaiTroTaiKhoan.CANDIDATE);

        mockMvc.perform(get("/api/v1/admin/stats")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void missingTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/admin/stats"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_UNAUTHORIZED"));
    }

    private void authenticateAsAdmin() {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt(VaiTroTaiKhoan.ADMIN));
        when(taiKhoanRepository.findById(1L)).thenReturn(java.util.Optional.of(account(VaiTroTaiKhoan.ADMIN)));
    }

    private void authenticateAs(VaiTroTaiKhoan role) {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt(role));
        when(taiKhoanRepository.findById(1L)).thenReturn(java.util.Optional.of(account(role)));
    }

    private static Jwt jwt(VaiTroTaiKhoan role) {
        return Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject("1")
                .claim("email", "admin@example.com")
                .claim("role", role.name())
                .build();
    }

    private static TaiKhoan account(VaiTroTaiKhoan role) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(1L);
        account.setEmail("admin@example.com");
        account.setRole(role);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        return account;
    }
}
