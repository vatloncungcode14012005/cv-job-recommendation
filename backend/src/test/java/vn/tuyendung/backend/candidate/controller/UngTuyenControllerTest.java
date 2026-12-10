package vn.tuyendung.backend.candidate.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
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
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import vn.tuyendung.backend.auth.config.SecurityConfig;
import vn.tuyendung.backend.candidate.dto.UngTuyenListItemResponse;
import vn.tuyendung.backend.candidate.dto.UngTuyenRequest;
import vn.tuyendung.backend.candidate.dto.UngTuyenResponse;
import vn.tuyendung.backend.candidate.dto.UngTuyenRutResponse;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.candidate.service.UngTuyenService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

@WebMvcTest(UngTuyenController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class UngTuyenControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @MockitoBean
    private UngTuyenService ungTuyenService;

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
    void appliesAndReturns201() throws Exception {
        when(ungTuyenService.apply(any(TaiKhoan.class), any(UngTuyenRequest.class))).thenReturn(
                new UngTuyenResponse(
                        55L, 100L, 7L, "Em rất quan tâm vị trí này.",
                        TrangThaiUngTuyen.SUBMITTED,
                        OffsetDateTime.parse("2026-12-07T10:15:30+07:00"),
                        new BigDecimal("88.50"),
                        List.of("Java", "Spring"), List.of("Docker")));

        mockMvc.perform(post("/api/v1/jobs/100/apply")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"cvId": 7, "coverLetter": "Em rất quan tâm vị trí này."}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.applicationId").value(55))
                .andExpect(jsonPath("$.jobId").value(100))
                .andExpect(jsonPath("$.cvId").value(7))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.matchScore").value(88.50))
                .andExpect(jsonPath("$.matchedSkills[0]").value("Java"))
                .andExpect(jsonPath("$.missingSkills[0]").value("Docker"));
    }

    @Test
    void listsApplicationsWithStatus() throws Exception {
        when(ungTuyenService.list(any(TaiKhoan.class))).thenReturn(List.of(
                new UngTuyenListItemResponse(
                        55L, 100L, "Backend Developer", "ACME", "Hà Nội",
                        TrangThaiUngTuyen.SUBMITTED,
                        OffsetDateTime.parse("2026-12-07T10:15:30+07:00"),
                        new BigDecimal("88.50"),
                        true)));

        mockMvc.perform(get("/api/v1/candidates/me/applications")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].applicationId").value(55))
                .andExpect(jsonPath("$[0].jobTitle").value("Backend Developer"))
                .andExpect(jsonPath("$[0].status").value("SUBMITTED"))
                .andExpect(jsonPath("$[0].canWithdraw").value(true));
    }

    @Test
    void withdrawsApplication() throws Exception {
        when(ungTuyenService.withdraw(any(TaiKhoan.class), org.mockito.ArgumentMatchers.eq(55L)))
                .thenReturn(new UngTuyenRutResponse(
                        55L, TrangThaiUngTuyen.WITHDRAWN,
                        OffsetDateTime.parse("2026-12-07T11:00:00+07:00")));

        mockMvc.perform(delete("/api/v1/candidates/me/applications/55")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationId").value(55))
                .andExpect(jsonPath("$.status").value("WITHDRAWN"));
    }

    @Test
    void returns409WhenWithdrawingFinishedApplication() throws Exception {
        when(ungTuyenService.withdraw(any(TaiKhoan.class), org.mockito.ArgumentMatchers.eq(55L)))
                .thenThrow(new AuthException(HttpStatus.CONFLICT, "UNG_TUYEN_NOT_WITHDRAWABLE",
                        "Hồ sơ đã kết thúc nên không thể rút."));

        mockMvc.perform(delete("/api/v1/candidates/me/applications/55")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("UNG_TUYEN_NOT_WITHDRAWABLE"));
    }

    @Test
    void returns400WhenCvIdMissing() throws Exception {
        mockMvc.perform(post("/api/v1/jobs/100/apply")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"coverLetter": "Xin chào"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH_VALIDATION_ERROR"));
    }

    @Test
    void returns404WhenCvNotFound() throws Exception {
        when(ungTuyenService.apply(any(TaiKhoan.class), any(UngTuyenRequest.class))).thenThrow(
                new AuthException(HttpStatus.NOT_FOUND, "CV_NOT_FOUND", "Không tìm thấy CV."));

        mockMvc.perform(post("/api/v1/jobs/100/apply")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"cvId": 7}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("CV_NOT_FOUND"));
    }

    @Test
    void returns403ForEmployer() throws Exception {
        when(jwtService.parseAccessToken("employer-token")).thenReturn(jwt("2", "EMPLOYER"));
        when(taiKhoanRepository.findById(2L)).thenReturn(Optional.of(account(2L, VaiTroTaiKhoan.EMPLOYER)));

        mockMvc.perform(post("/api/v1/jobs/100/apply")
                        .header("Authorization", "Bearer employer-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"cvId": 7}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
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
