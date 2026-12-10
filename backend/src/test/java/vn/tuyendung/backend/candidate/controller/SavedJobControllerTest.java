package vn.tuyendung.backend.candidate.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import vn.tuyendung.backend.auth.config.SecurityConfig;
import vn.tuyendung.backend.candidate.dto.PhanHoiResponse;
import vn.tuyendung.backend.candidate.dto.SavedJobListItemResponse;
import vn.tuyendung.backend.candidate.entity.HanhDongPhanHoi;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.candidate.service.HoSoNotFoundException;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.candidate.service.PhanHoiService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

@WebMvcTest(SavedJobController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class SavedJobControllerTest {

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
    void listsSavedJobs() throws Exception {
        when(phanHoiService.listSaved(any(TaiKhoan.class))).thenReturn(List.of(
                new SavedJobListItemResponse(
                        100L, "Backend Developer", "ACME", "logo.png", "Hà Nội", "FULLTIME",
                        new BigDecimal("1500"), new BigDecimal("2500"),
                        LocalDate.parse("2026-12-30"), 3L, "IT",
                        OffsetDateTime.parse("2026-12-08T10:00:00+07:00"), true)));

        mockMvc.perform(get("/api/v1/candidates/me/saved-jobs")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].jobId").value(100))
                .andExpect(jsonPath("$[0].title").value("Backend Developer"))
                .andExpect(jsonPath("$[0].companyName").value("ACME"))
                .andExpect(jsonPath("$[0].open").value(true));
    }

    @Test
    void returnsEmptyListWhenNothingSaved() throws Exception {
        when(phanHoiService.listSaved(any(TaiKhoan.class))).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/candidates/me/saved-jobs")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void returns404WhenProfileNotFound() throws Exception {
        when(phanHoiService.listSaved(any(TaiKhoan.class)))
                .thenThrow(new HoSoNotFoundException(1L));

        mockMvc.perform(get("/api/v1/candidates/me/saved-jobs")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("HOSO_NOT_FOUND"));
    }

    @Test
    void saveJobReturns201() throws Exception {
        when(phanHoiService.saveJob(any(TaiKhoan.class), eq(100L))).thenReturn(
                new PhanHoiResponse(12L, 100L, HanhDongPhanHoi.SAVE,
                        OffsetDateTime.parse("2026-12-08T10:00:00+07:00")));

        mockMvc.perform(post("/api/v1/candidates/me/saved-jobs/100")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.jobId").value(100))
                .andExpect(jsonPath("$.action").value("SAVE"));
    }

    @Test
    void unsaveJobReturns204() throws Exception {
        mockMvc.perform(delete("/api/v1/candidates/me/saved-jobs/100")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNoContent());

        verify(phanHoiService).unsaveJob(any(TaiKhoan.class), eq(100L));
    }

    @Test
    void returns403ForEmployer() throws Exception {
        when(jwtService.parseAccessToken("employer-token")).thenReturn(jwt("2", "EMPLOYER"));
        when(taiKhoanRepository.findById(2L)).thenReturn(Optional.of(account(2L, VaiTroTaiKhoan.EMPLOYER)));

        mockMvc.perform(get("/api/v1/candidates/me/saved-jobs")
                        .header("Authorization", "Bearer employer-token"))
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
