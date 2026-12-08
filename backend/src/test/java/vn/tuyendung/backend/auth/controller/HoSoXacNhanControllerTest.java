package vn.tuyendung.backend.auth.controller;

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
import vn.tuyendung.backend.auth.dto.ProfileConfirmResponse;
import vn.tuyendung.backend.auth.dto.ProfileConfirmScreenResponse;
import vn.tuyendung.backend.auth.dto.SkillResponse;
import vn.tuyendung.backend.auth.entity.NguonKyNang;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiHoSo;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTrichXuat;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.auth.service.HoSoNotFoundException;
import vn.tuyendung.backend.auth.service.HoSoXacNhanService;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HoSoXacNhanController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class HoSoXacNhanControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @MockitoBean
    private HoSoXacNhanService hoSoXacNhanService;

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
    void getScreenReturns200() throws Exception {
        when(hoSoXacNhanService.getScreen(any(TaiKhoan.class))).thenReturn(new ProfileConfirmScreenResponse(
                2L, "Nguyen Van A", "Backend Developer", "Ha Noi", TrangThaiHoSo.PENDING_CONFIRM,
                6L, "cv.pdf", TrangThaiTrichXuat.DONE,
                List.of(new SkillResponse(1L, "Java", 4, NguonKyNang.MANUAL)),
                List.of(), List.of(), false));

        mockMvc.perform(get("/api/v1/candidates/me/ho-so/xac-nhan")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileId").value(2))
                .andExpect(jsonPath("$.profileStatus").value("PENDING_CONFIRM"))
                .andExpect(jsonPath("$.primaryCvId").value(6))
                .andExpect(jsonPath("$.skills[0].ten").value("Java"))
                .andExpect(jsonPath("$.hasVector").value(false));
    }

    @Test
    void getScreenReturns404WhenProfileMissing() throws Exception {
        when(hoSoXacNhanService.getScreen(any(TaiKhoan.class)))
                .thenThrow(new HoSoNotFoundException(1L));

        mockMvc.perform(get("/api/v1/candidates/me/ho-so/xac-nhan")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("HOSO_NOT_FOUND"));
    }

    @Test
    void replaceSkillsReturns200() throws Exception {
        when(hoSoXacNhanService.replaceSkills(any(TaiKhoan.class), any())).thenReturn(
                List.of(new SkillResponse(1L, "Java", 4, NguonKyNang.MANUAL)));

        mockMvc.perform(put("/api/v1/candidates/me/ky-nang")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"ten\":\"Java\",\"capDo\":4}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ten").value("Java"))
                .andExpect(jsonPath("$[0].capDo").value(4));
    }

    @Test
    void replaceSkillsReturns400WhenInvalid() throws Exception {
        mockMvc.perform(put("/api/v1/candidates/me/ky-nang")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"ten\":\"\",\"capDo\":9}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_VALIDATION_ERROR"));
    }

    @Test
    void confirmReturns200() throws Exception {
        when(hoSoXacNhanService.confirm(any(TaiKhoan.class))).thenReturn(
                new ProfileConfirmResponse(2L, TrangThaiHoSo.CONFIRMED, false));

        mockMvc.perform(post("/api/v1/candidates/me/ho-so/xac-nhan")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileStatus").value("CONFIRMED"));
    }

    @Test
    void confirmReturns409WhenNoCv() throws Exception {
        when(hoSoXacNhanService.confirm(any(TaiKhoan.class))).thenThrow(
                new AuthException(HttpStatus.CONFLICT, "CV_REQUIRED",
                        "Bạn cần tải CV trước khi xác nhận hồ sơ."));

        mockMvc.perform(post("/api/v1/candidates/me/ho-so/xac-nhan")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CV_REQUIRED"));
    }

    @Test
    void confirmReturns400WhenNoSkill() throws Exception {
        when(hoSoXacNhanService.confirm(any(TaiKhoan.class))).thenThrow(
                new AuthException(HttpStatus.BAD_REQUEST, "HOSO_EMPTY_SKILLS",
                        "Cần ít nhất một kỹ năng để tính điểm phù hợp."));

        mockMvc.perform(post("/api/v1/candidates/me/ho-so/xac-nhan")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("HOSO_EMPTY_SKILLS"));
    }

    @Test
    void confirmReturns403ForEmployer() throws Exception {
        when(jwtService.parseAccessToken("employer-token")).thenReturn(jwt("2", "EMPLOYER"));
        when(taiKhoanRepository.findById(2L)).thenReturn(Optional.of(account(2L, VaiTroTaiKhoan.EMPLOYER)));

        mockMvc.perform(post("/api/v1/candidates/me/ho-so/xac-nhan")
                        .header("Authorization", "Bearer employer-token"))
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
