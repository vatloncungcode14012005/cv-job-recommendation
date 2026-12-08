package vn.tuyendung.backend.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import vn.tuyendung.backend.auth.config.SecurityConfig;
import vn.tuyendung.backend.auth.dto.PhanHoiRequest;
import vn.tuyendung.backend.auth.dto.PhanHoiResponse;
import vn.tuyendung.backend.auth.entity.HanhDongPhanHoi;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.auth.service.HoSoNotFoundException;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.auth.service.PhanHoiService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

@WebMvcTest(PhanHoiController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class PhanHoiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @MockitoBean
    private PhanHoiService phanHoiService;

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
    void recordsEventAndReturns201() throws Exception {
        when(phanHoiService.record(any(TaiKhoan.class), any(PhanHoiRequest.class))).thenReturn(
                new PhanHoiResponse(
                        42L, 100L, HanhDongPhanHoi.SAVE,
                        OffsetDateTime.parse("2026-12-08T10:15:30+07:00")));

        mockMvc.perform(post("/api/v1/candidates/me/feedback")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId": 100, "action": "SAVE"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.feedbackId").value(42))
                .andExpect(jsonPath("$.jobId").value(100))
                .andExpect(jsonPath("$.action").value("SAVE"))
                .andExpect(jsonPath("$.recordedAt").exists());
    }

    @Test
    void returns400WhenActionMissing() throws Exception {
        mockMvc.perform(post("/api/v1/candidates/me/feedback")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId": 100}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_VALIDATION_ERROR"));
    }

    @Test
    void returns400WhenActionInvalid() throws Exception {
        mockMvc.perform(post("/api/v1/candidates/me/feedback")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId": 100, "action": "LIKE"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_INVALID_REQUEST"));
    }

    @Test
    void returns404WhenJobNotFound() throws Exception {
        when(phanHoiService.record(any(TaiKhoan.class), any(PhanHoiRequest.class))).thenThrow(
                new AuthException(HttpStatus.NOT_FOUND, "TIN_NOT_FOUND",
                        "Không tìm thấy tin tuyển dụng."));

        mockMvc.perform(post("/api/v1/candidates/me/feedback")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId": 999, "action": "SAVE"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TIN_NOT_FOUND"));
    }

    @Test
    void returns404WhenProfileNotFound() throws Exception {
        when(phanHoiService.record(any(TaiKhoan.class), any(PhanHoiRequest.class)))
                .thenThrow(new HoSoNotFoundException(1L));

        mockMvc.perform(post("/api/v1/candidates/me/feedback")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId": 100, "action": "VIEW"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("HOSO_NOT_FOUND"));
    }

    @Test
    void returns403ForEmployer() throws Exception {
        when(jwtService.parseAccessToken("employer-token")).thenReturn(jwt("2", "EMPLOYER"));
        when(taiKhoanRepository.findById(2L)).thenReturn(Optional.of(account(2L, VaiTroTaiKhoan.EMPLOYER)));

        mockMvc.perform(post("/api/v1/candidates/me/feedback")
                        .header("Authorization", "Bearer employer-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId": 100, "action": "SAVE"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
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
