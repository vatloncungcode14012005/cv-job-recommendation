package vn.tuyendung.backend.candidate.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.tuyendung.backend.auth.config.SecurityConfig;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.candidate.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.candidate.service.HoSoDaTonTaiException;
import vn.tuyendung.backend.candidate.service.HoSoNotFoundException;
import vn.tuyendung.backend.candidate.service.HoSoUngVienService;
import vn.tuyendung.backend.candidate.dto.ProfileCreateRequest;
import vn.tuyendung.backend.candidate.dto.ProfileUpdateRequest;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import vn.tuyendung.backend.candidate.dto.HoSoResponse;
import vn.tuyendung.backend.candidate.entity.TrangThaiHoSo;

@WebMvcTest(HoSoUngVienController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class HoSoUngVienControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @MockitoBean
    private HoSoUngVienRepository hoSoUngVienRepository;

    @MockitoBean
    private HoSoUngVienService hoSoUngVienService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createHoSoReturns201() throws Exception {
        TaiKhoan candidate = candidate("1");
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(candidate));
        when(hoSoUngVienService.createHoSo(any(TaiKhoan.class), any(ProfileCreateRequest.class))).thenReturn(hoSoResponse(1L, candidate, "Nguyen Van A", 20_000_000L, 30_000_000L, true));

        mockMvc.perform(post("/api/v1/candidates/me/profile")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "fullName": "Nguyễn Văn A",
                                  "email": "a@example.com",
                                  "phone": "0901234567",
                                  "location": "Hà Nội",
                                  "desiredSalaryMin": 20000000,
                                  "desiredSalaryMax": 30000000,
                                  "desiredPosition": "Lập trình viên",
                                  "workType": "FULLTIME"
                                }
                                """.trim())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fullName").value("Nguyen Van A"))
                .andExpect(jsonPath("$.email").value("c@example.com"))
                .andExpect(jsonPath("$.desiredSalaryMin").value(20000000))
                .andExpect(jsonPath("$.visibilityFlag").value(true))
                .andExpect(jsonPath("$.profileStatus").value("NO_CV"));
    }

    @Test
    void createHoSoReturns400WhenHotenEmpty() throws Exception {
        mockMvc.perform(post("/api/v1/candidates/me/profile")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "fullName": "   ",
                                  "email": "a@example.com"
                                }
                                """.trim())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH_VALIDATION_ERROR"));
    }

    @Test
    void createHoSoReturns400WhenLuongMinGreaterThanMax() throws Exception {
        mockMvc.perform(post("/api/v1/candidates/me/profile")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "fullName": "Nguyễn Văn A",
                                  "email": "a@example.com",
                                  "desiredSalaryMin": 30000000,
                                  "desiredSalaryMax": 20000000
                                }
                                """.trim())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH_VALIDATION_ERROR"));
    }

    @Test
    void createHoSoReturns400WhenLuongAm() throws Exception {
        mockMvc.perform(post("/api/v1/candidates/me/profile")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "fullName": "Nguyễn Văn A",
                                  "email": "a@example.com",
                                  "desiredSalaryMin": -1,
                                  "desiredSalaryMax": 20000000
                                }
                                """.trim())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH_VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.message").value("Mức lương không được là số âm."));
    }

    @Test
    void createHoSoReturns400WhenLuongMaxAm() throws Exception {
        mockMvc.perform(post("/api/v1/candidates/me/profile")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "fullName": "Nguyễn Văn A",
                                  "email": "a@example.com",
                                  "desiredSalaryMin": 20000000,
                                  "desiredSalaryMax": -5000000
                                }
                                """.trim())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH_VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.message").value("Mức lương không được là số âm."));
    }

    @Test
    void createHoSoReturns201WhenOnlyLuongMin() throws Exception {
        TaiKhoan candidate = candidate("1");
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(candidate));
        when(hoSoUngVienService.createHoSo(any(TaiKhoan.class), any(ProfileCreateRequest.class)))
                .thenReturn(hoSoResponse(1L, candidate, "Nguyễn Văn A", 20000000L, 0L, true));

        mockMvc.perform(post("/api/v1/candidates/me/profile")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "fullName": "Nguyễn Văn A",
                                  "email": "a@example.com",
                                  "desiredSalaryMin": 20000000
                                }
                                """.trim())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isCreated());
    }

    @Test
    void createHoSoReturns409WhenAlreadyExists() throws Exception {
        TaiKhoan candidate = candidate("1");
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(candidate));
        when(hoSoUngVienService.createHoSo(any(TaiKhoan.class), any(ProfileCreateRequest.class)))
                .thenThrow(new HoSoDaTonTaiException(1L));

        mockMvc.perform(post("/api/v1/candidates/me/profile")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "fullName": "Nguyễn Văn A",
                                  "email": "a@example.com"
                                }
                                """.trim())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("HOSO_ALREADY_EXISTS"));
    }

    @Test
    void getHoSoReturns200() throws Exception {
        TaiKhoan candidate = candidate("1");
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(candidate));
        when(hoSoUngVienService.getHoSo(any(TaiKhoan.class))).thenReturn(hoSoResponse(1L, candidate, "Nguyen Van A", 20_000_000L, 30_000_000L, true));

        mockMvc.perform(get("/api/v1/candidates/me/profile")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Nguyen Van A"));
    }

    @Test
    void getHoSoReturns404WhenNotFound() throws Exception {
        TaiKhoan candidate = candidate("1");
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(candidate));
        when(hoSoUngVienService.getHoSo(any(TaiKhoan.class)))
                .thenThrow(new HoSoNotFoundException(1L));

        mockMvc.perform(get("/api/v1/candidates/me/profile")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("HOSO_NOT_FOUND"));
    }

    @Test
    void updateHoSoReturns200() throws Exception {
        TaiKhoan candidate = candidate("1");
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(candidate));
        when(hoSoUngVienService.updateHoSo(any(TaiKhoan.class), any(ProfileUpdateRequest.class)))
                .thenReturn(hoSoResponse(1L, candidate, "Nguyen Van A Updated", 25_000_000L, 35_000_000L, false));

        mockMvc.perform(put("/api/v1/candidates/me/profile")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "fullName": "Nguyễn Văn A Updated",
                                  "email": "a@example.com",
                                  "phone": "0901111111",
                                  "location": "Hà Nội",
                                  "desiredSalaryMin": 25000000,
                                  "desiredSalaryMax": 35000000,
                                  "desiredPosition": "Lập trình viên",
                                  "workType": "FULLTIME",
                                  "visibilityFlag": false
                                }
                                """.trim())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Nguyen Van A Updated"))
                .andExpect(jsonPath("$.visibilityFlag").value(false))
                .andExpect(jsonPath("$.desiredSalaryMin").value(25000000));
    }

    @Test
    void updateVisibilityReturns200() throws Exception {
        TaiKhoan candidate = candidate("1");
        when(hoSoUngVienService.updateVisibility(any(TaiKhoan.class), eq(false)))
                .thenReturn(hoSoResponse(1L, candidate, "Nguyen Van A", 20_000_000L, 30_000_000L, false));

        mockMvc.perform(put("/api/v1/candidates/me/visibility")
                        .header("Authorization", "Bearer token")
                        .content("{\"visibilityFlag\": false}")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visibilityFlag").value(false));
    }

    @Test
    void updateVisibilityReturns400WhenFlagMissing() throws Exception {
        mockMvc.perform(put("/api/v1/candidates/me/visibility")
                        .header("Authorization", "Bearer token")
                        .content("{}")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH_VALIDATION_ERROR"));
    }

    @Test
    void updateVisibilityReturns404WhenHoSoMissing() throws Exception {
        when(hoSoUngVienService.updateVisibility(any(TaiKhoan.class), eq(true)))
                .thenThrow(new HoSoNotFoundException(1L));

        mockMvc.perform(put("/api/v1/candidates/me/visibility")
                        .header("Authorization", "Bearer token")
                        .content("{\"visibilityFlag\": true}")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("HOSO_NOT_FOUND"));
    }

    @Test
    void withdrawConsentAndDeleteReturns200() throws Exception {
        mockMvc.perform(delete("/api/v1/candidates/me")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Đã rút đồng ý và xóa dữ liệu cá nhân theo yêu cầu."));

        verify(hoSoUngVienService).withdrawConsentAndDeleteData(any(TaiKhoan.class));
    }

    @Test
    void employerCannotToggleVisibility() throws Exception {
        TaiKhoan employer = employer("1");
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "EMPLOYER"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(employer));

        mockMvc.perform(put("/api/v1/candidates/me/visibility")
                        .header("Authorization", "Bearer token")
                        .content("{\"visibilityFlag\": false}")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void employerCannotManageHoSo() throws Exception {
        TaiKhoan employer = employer("1");
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "EMPLOYER"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(employer));

        mockMvc.perform(post("/api/v1/candidates/me/profile")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "fullName": "Nguyễn Văn A",
                                  "email": "a@example.com"
                                }
                                """.trim())
                        .contentType(MediaType.APPLICATION_JSON))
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

    @BeforeEach
    void setUpCandidateAuth() throws Exception {
        TaiKhoan candidate = this.candidate("1");
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(candidate));
    }

    private TaiKhoan candidate(String id) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(Long.valueOf(id));
        account.setEmail("c@example.com");
        account.setRole(VaiTroTaiKhoan.CANDIDATE);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        return account;
    }

    private TaiKhoan employer(String id) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(Long.valueOf(id));
        account.setEmail("e@example.com");
        account.setRole(VaiTroTaiKhoan.EMPLOYER);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        return account;
    }

    private static vn.tuyendung.backend.candidate.dto.HoSoResponse hoSoResponse(
            Long id, TaiKhoan account, String fullName, long salaryMin, long salaryMax, boolean visibilityFlag) {
        return new vn.tuyendung.backend.candidate.dto.HoSoResponse(
                id,
                account.getAccountId(),
                fullName,
                account.getEmail(),
                "0901234567",
                "Ha Noi",
                "Lap trinh vien",
                salaryMin,
                salaryMax,
                "FULLTIME",
                visibilityFlag,
                vn.tuyendung.backend.candidate.entity.TrangThaiHoSo.NO_CV,
                OffsetDateTime.now()
        );
    }
}
