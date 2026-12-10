package vn.tuyendung.backend.employer.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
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
import vn.tuyendung.backend.employer.dto.HoSoCongTyDTO;
import vn.tuyendung.backend.employer.dto.HoSoCongTyResult;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.employer.exception.IndustryNotValidException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.employer.service.CongTyService;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

@WebMvcTest(CongTyController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class CongTyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @MockitoBean
    private CongTyService congTyService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getHoSoReturns200WhenExists() throws Exception {
        authenticateAsEmployer();

        HoSoCongTyDTO dto = dto(1L, "Công ty Test");
        when(congTyService.getHoSo(1L)).thenReturn(Optional.of(dto));

        mockMvc.perform(get("/api/v1/employers/me/company").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyId").value(1))
                .andExpect(jsonPath("$.name").value("Công ty Test"))
                .andExpect(jsonPath("$.website").value("https://example.com"))
                .andExpect(jsonPath("$.industryId").value(1));
    }

    @Test
    void getHoSoReturns404WhenNotExists() throws Exception {
        authenticateAsEmployer();
        when(congTyService.getHoSo(1L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/employers/me/company").header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound());
    }

    @Test
    void putReturns201WhenCreated() throws Exception {
        authenticateAsEmployer();

        HoSoCongTyDTO dto = dto(10L, "Công ty Mới");
        when(congTyService.capNhatHoSo(eq(1L), any(HoSoCongTyDTO.class)))
                .thenReturn(new HoSoCongTyResult(dto, true));

        mockMvc.perform(put("/api/v1/employers/me/company")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Công ty Mới",
                                  "website": "https://moi.com",
                                  "address": "TP.HCM",
                                  "description": "Mô tả",
                                  "logoUrl": "https://moi.com/logo.png",
                                  "industryId": 1,
                                  "companySize": "50-100"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.companyId").value(10))
                .andExpect(jsonPath("$.name").value("Công ty Mới"));
    }

    @Test
    void putReturns200WhenUpdated() throws Exception {
        authenticateAsEmployer();

        HoSoCongTyDTO dto = dto(5L, "Công ty Đã Cập Nhật");
        when(congTyService.capNhatHoSo(eq(1L), any(HoSoCongTyDTO.class)))
                .thenReturn(new HoSoCongTyResult(dto, false));

        mockMvc.perform(put("/api/v1/employers/me/company")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Công ty Đã Cập Nhật\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyId").value(5))
                .andExpect(jsonPath("$.name").value("Công ty Đã Cập Nhật"));
    }

    @Test
    void putReturns400WhenNameBlank() throws Exception {
        authenticateAsEmployer();

        mockMvc.perform(put("/api/v1/employers/me/company")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH_VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.message").value("Vui lòng nhập tên công ty."));
    }

    @Test
    void putReturns400WhenIndustryInvalid() throws Exception {
        authenticateAsEmployer();
        when(congTyService.capNhatHoSo(eq(1L), any(HoSoCongTyDTO.class)))
                .thenThrow(new IndustryNotValidException("industryId không hợp lệ"));

        mockMvc.perform(put("/api/v1/employers/me/company")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Công ty Test\",\"industryId\":999}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("CONGTY_INDUSTRY_INVALID"));
    }

    @Test
    void candidateCannotReachCompanyApi() throws Exception {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(
                account(VaiTroTaiKhoan.CANDIDATE)
        ));

        mockMvc.perform(get("/api/v1/employers/me/company").header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void missingTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/employers/me/company"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_UNAUTHORIZED"));
    }

    private void authenticateAsEmployer() {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "EMPLOYER"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(
                account(VaiTroTaiKhoan.EMPLOYER)
        ));
    }

    private static Jwt jwt(String subject, String role) {
        return Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(subject)
                .claim("email", "employer@example.com")
                .claim("role", role)
                .build();
    }

    private static TaiKhoan account(VaiTroTaiKhoan role) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(1L);
        account.setEmail("employer@example.com");
        account.setRole(role);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        return account;
    }

    private static HoSoCongTyDTO dto(Long companyId, String name) {
        HoSoCongTyDTO dto = new HoSoCongTyDTO();
        dto.setCompanyId(companyId);
        dto.setAccountId(1L);
        dto.setName(name);
        dto.setWebsite("https://example.com");
        dto.setAddress("Hà Nội");
        dto.setDescription("Mô tả công ty");
        dto.setLogoUrl("https://example.com/logo.png");
        dto.setIndustryId(1L);
        dto.setCompanySize("10-50");
        dto.setCreatedAt(Instant.parse("2026-12-01T00:00:00Z"));
        dto.setUpdatedAt(Instant.parse("2026-12-01T00:00:00Z"));
        return dto;
    }
}
