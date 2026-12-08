package vn.tuyendung.backend.auth.controller;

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
import vn.tuyendung.backend.auth.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.auth.service.HoSoDaTonTaiException;
import vn.tuyendung.backend.auth.service.HoSoNotFoundException;
import vn.tuyendung.backend.auth.service.HoSoUngVienService;
import vn.tuyendung.backend.auth.dto.ProfileCreateRequest;
import vn.tuyendung.backend.auth.dto.ProfileUpdateRequest;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

        mockMvc.perform(post("/api/v1/candidates/me/ho-so")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "hoTen": "Nguyễn Văn A",
                                  "email": "a@example.com",
                                  "sdt": "0901234567",
                                  "diaChi": "Hà Nội",
                                  "luongMin": 20000000,
                                  "luongMax": 30000000,
                                  "viTriMongMuon": "Lập trình viên",
                                  "diaDiemMongMuon": "Hà Nội",
                                  "hinhThucLam": "Toàn thời gian",
                                  "hinhThucLamMoTa": "Full-stack web",
                                  "noiQuanHe": "zalo: 0901234567"
                                }
                                """.trim())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fullName").value("Nguyen Van A"))
                .andExpect(jsonPath("$.email").value("c@example.com"))
                .andExpect(jsonPath("$.luongMin").value(20000000))
                .andExpect(jsonPath("$.visibilityFlag").value(true))
                .andExpect(jsonPath("$.profileStatus").value("NO_CV"));
    }

    @Test
    void createHoSoReturns400WhenHotenEmpty() throws Exception {
        mockMvc.perform(post("/api/v1/candidates/me/ho-so")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "hoTen": "   ",
                                  "email": "a@example.com"
                                }
                                """.trim())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_VALIDATION_ERROR"));
    }

    @Test
    void createHoSoReturns400WhenLuongMinGreaterThanMax() throws Exception {
        mockMvc.perform(post("/api/v1/candidates/me/ho-so")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "hoTen": "Nguyễn Văn A",
                                  "email": "a@example.com",
                                  "luongMin": 30000000,
                                  "luongMax": 20000000
                                }
                                """.trim())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_VALIDATION_ERROR"));
    }

    @Test
    void createHoSoReturns400WhenLuongAm() throws Exception {
        mockMvc.perform(post("/api/v1/candidates/me/ho-so")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "hoTen": "Nguyễn Văn A",
                                  "email": "a@example.com",
                                  "luongMin": -1,
                                  "luongMax": 20000000
                                }
                                """.trim())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Mức lương không được là số âm."));
    }

    @Test
    void createHoSoReturns400WhenLuongMaxAm() throws Exception {
        mockMvc.perform(post("/api/v1/candidates/me/ho-so")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "hoTen": "Nguyễn Văn A",
                                  "email": "a@example.com",
                                  "luongMin": 20000000,
                                  "luongMax": -5000000
                                }
                                """.trim())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Mức lương không được là số âm."));
    }

    @Test
    void createHoSoReturns201WhenOnlyLuongMin() throws Exception {
        TaiKhoan candidate = candidate("1");
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(candidate));
        when(hoSoUngVienService.createHoSo(any(TaiKhoan.class), any(ProfileCreateRequest.class)))
                .thenReturn(hoSoResponse(1L, candidate, "Nguyễn Văn A", 20000000L, 0L, true));

        mockMvc.perform(post("/api/v1/candidates/me/ho-so")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "hoTen": "Nguyễn Văn A",
                                  "email": "a@example.com",
                                  "luongMin": 20000000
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

    // keep candidate auth already set in @BeforeEach, no override

        mockMvc.perform(post("/api/v1/candidates/me/ho-so")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "hoTen": "Nguyễn Văn A",
                                  "email": "a@example.com"
                                }
                                """.trim())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("HOSO_ALREADY_EXISTS"));
    }

    @Test
    void getHoSoReturns200() throws Exception {
        TaiKhoan candidate = candidate("1");
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(candidate));
        when(hoSoUngVienService.getHoSo(any(TaiKhoan.class))).thenReturn(hoSoResponse(1L, candidate, "Nguyen Van A", 20_000_000L, 30_000_000L, true));

        mockMvc.perform(get("/api/v1/candidates/me/ho-so")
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

        mockMvc.perform(get("/api/v1/candidates/me/ho-so")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("HOSO_NOT_FOUND"));
    }

    @Test
    void updateHoSoReturns200() throws Exception {
        TaiKhoan candidate = candidate("1");
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(candidate));
        when(hoSoUngVienService.updateHoSo(any(TaiKhoan.class), any(ProfileUpdateRequest.class)))
                .thenReturn(hoSoResponse(1L, candidate, "Nguyen Van A Updated", 25_000_000L, 35_000_000L, false));

        mockMvc.perform(put("/api/v1/candidates/me/ho-so")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "hoTen": "Nguyễn Văn A Updated",
                                  "email": "a@example.com",
                                  "sdt": "0901111111",
                                  "diaChi": "Hà Nội",
                                  "luongMin": 25000000,
                                  "luongMax": 35000000,
                                  "viTriMongMuon": "Lập trình viên",
                                  "diaDiemMongMuon": "Hà Nội",
                                  "hinhThucLam": "Toàn thời gian",
                                  "hinhThucLamMoTa": "Full-stack web",
                                  "noiQuanHe": "zalo: 0901111111",
                                  "visibilityFlag": false
                                }
                                """.trim())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Nguyen Van A Updated"))
                .andExpect(jsonPath("$.visibilityFlag").value(false))
                .andExpect(jsonPath("$.luongMin").value(25000000));
    }

    @Test
    void updateVisibilityReturns200() throws Exception {
        TaiKhoan candidate = candidate("1");
        when(hoSoUngVienService.updateVisibility(any(TaiKhoan.class), eq(false)))
                .thenReturn(hoSoResponse(1L, candidate, "Nguyen Van A", 20_000_000L, 30_000_000L, false));

        mockMvc.perform(patch("/api/v1/candidates/me/ho-so/visibility")
                        .header("Authorization", "Bearer token")
                        .content("{\"visibilityFlag\": false}")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visibilityFlag").value(false));
    }

    @Test
    void updateVisibilityReturns400WhenFlagMissing() throws Exception {
        mockMvc.perform(patch("/api/v1/candidates/me/ho-so/visibility")
                        .header("Authorization", "Bearer token")
                        .content("{}")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_VALIDATION_ERROR"));
    }

    @Test
    void updateVisibilityReturns404WhenHoSoMissing() throws Exception {
        when(hoSoUngVienService.updateVisibility(any(TaiKhoan.class), eq(true)))
                .thenThrow(new HoSoNotFoundException(1L));

        mockMvc.perform(patch("/api/v1/candidates/me/ho-so/visibility")
                        .header("Authorization", "Bearer token")
                        .content("{\"visibilityFlag\": true}")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("HOSO_NOT_FOUND"));
    }

    @Test
    void employerCannotToggleVisibility() throws Exception {
        TaiKhoan employer = employer("1");
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "EMPLOYER"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(employer));

        mockMvc.perform(patch("/api/v1/candidates/me/ho-so/visibility")
                        .header("Authorization", "Bearer token")
                        .content("{\"visibilityFlag\": false}")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void employerCannotManageHoSo() throws Exception {
        TaiKhoan employer = employer("1");
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "EMPLOYER"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(employer));

        mockMvc.perform(post("/api/v1/candidates/me/ho-so")
                        .header("Authorization", "Bearer token")
                        .content("""
                                {
                                  "hoTen": "Nguyễn Văn A",
                                  "email": "a@example.com"
                                }
                                """.trim())
                        .contentType(MediaType.APPLICATION_JSON))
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

    private static vn.tuyendung.backend.auth.dto.HoSoResponse hoSoResponse(
            Long id, TaiKhoan account, String hoTen, long luongMin, long luongMax, boolean visibilityFlag) {
        return new vn.tuyendung.backend.auth.dto.HoSoResponse(
                id,
                account.getAccountId(),
                hoTen,
                account.getEmail(),
                "0901234567",
                "Ha Noi",
                "Lap trinh vien",
                null,
                luongMin,
                luongMax,
                "FULLTIME",
                null,
                null,
                visibilityFlag,
                vn.tuyendung.backend.auth.entity.TrangThaiHoSo.NO_CV,
                OffsetDateTime.now()
        );
    }
}
