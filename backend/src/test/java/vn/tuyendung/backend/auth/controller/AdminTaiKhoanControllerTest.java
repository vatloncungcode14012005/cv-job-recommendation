package vn.tuyendung.backend.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import vn.tuyendung.backend.auth.config.SecurityConfig;
import vn.tuyendung.backend.auth.dto.AdminTaiKhoanDetailResponse;
import vn.tuyendung.backend.auth.dto.AdminTaiKhoanListItemResponse;
import vn.tuyendung.backend.auth.dto.AdminTaiKhoanStatusRequest;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.auth.service.AdminTaiKhoanService;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

@WebMvcTest(AdminTaiKhoanController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class AdminTaiKhoanControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @MockitoBean
    private AdminTaiKhoanService adminTaiKhoanService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    // ----- danh sách -----

    @Test
    void listReturns200ForAdmin() throws Exception {
        authenticateAsAdmin();
        var item = item(1L);
        var page = new PageImpl<>(List.of(item), PageRequest.of(0, 20), 1);
        when(adminTaiKhoanService.list(any(), any(), any()))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/admin/accounts")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].accountId").value(1))
                .andExpect(jsonPath("$.content[0].email").value("admin@example.com"))
                .andExpect(jsonPath("$.content[0].role").value("ADMIN"))
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"));
    }

    @Test
    void listPassesPagingParameters() throws Exception {
        authenticateAsAdmin();
        when(adminTaiKhoanService.list(any(), any(), any()))
                .thenReturn(Page.empty());

        mockMvc.perform(get("/api/v1/admin/accounts")
                        .param("page", "2")
                        .param("size", "5")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk());
    }

    @Test
    void listFiltersByRole() throws Exception {
        authenticateAsAdmin();
        when(adminTaiKhoanService.list(eq(VaiTroTaiKhoan.ADMIN), any(), any()))
                .thenReturn(Page.empty());

        mockMvc.perform(get("/api/v1/admin/accounts")
                        .param("role", "ADMIN")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk());
    }

    @Test
    void listFiltersByStatus() throws Exception {
        authenticateAsAdmin();
        when(adminTaiKhoanService.list(
                any(), eq(TrangThaiTaiKhoan.ACTIVE), any()))
                .thenReturn(Page.empty());

        mockMvc.perform(get("/api/v1/admin/accounts")
                        .param("status", "ACTIVE")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk());
    }

    // ----- chi tiết -----

    @Test
    void detailReturns200ForAdmin() throws Exception {
        authenticateAsAdmin();
        var detail = detail(1L);
        when(adminTaiKhoanService.getDetail(1L)).thenReturn(detail);

        mockMvc.perform(get("/api/v1/admin/accounts/1")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId").value(1))
                .andExpect(jsonPath("$.email").value("admin@example.com"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void detailReturns404WhenNotFound() throws Exception {
        authenticateAsAdmin();
        when(adminTaiKhoanService.getDetail(999L))
                .thenThrow(new AuthException(HttpStatus.NOT_FOUND,
                        "AUTH_ACCOUNT_NOT_FOUND",
                        "Không tìm thấy tài khoản."));

        mockMvc.perform(get("/api/v1/admin/accounts/999")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("AUTH_ACCOUNT_NOT_FOUND"));
    }

    // ----- đổi trạng thái -----

    @Test
    void changeStatusReturns200ForAdminActiveToLocked() throws Exception {
        authenticateAsAdmin();
        // mock void method: doNothing mặc định
        mockMvc.perform(patch("/api/v1/admin/accounts/2/status")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newStatus\":\"LOCKED\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void changeStatusReturns200ForAdminLockedToActive() throws Exception {
        authenticateAsAdmin();
        mockMvc.perform(patch("/api/v1/admin/accounts/2/status")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newStatus\":\"ACTIVE\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void changeStatusReturns403WhenLockingOwnAccount() throws Exception {
        authenticateAsAdmin();
        doThrow(new AuthException(HttpStatus.FORBIDDEN,
                        "AUTH_CANNOT_LOCK_OWN_ACCOUNT",
                        "Không thể thay đổi trạng thái tài khoản của chính bạn."))
                .when(adminTaiKhoanService).capNhatTrangThai(eq(1L), anyLong(), any());

        mockMvc.perform(patch("/api/v1/admin/accounts/1/status")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newStatus\":\"LOCKED\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_CANNOT_LOCK_OWN_ACCOUNT"));
    }

    @Test
    void changeStatusReturns409WhenInvalidTransition() throws Exception {
        authenticateAsAdmin();
        doThrow(new AuthException(HttpStatus.CONFLICT,
                        "AUTH_INVALID_STATUS_TRANSITION",
                        "Chỉ cho phép bật/khóa tài khoản (ACTIVE / LOCKED)."))
                .when(adminTaiKhoanService).capNhatTrangThai(eq(2L), anyLong(), any());

        mockMvc.perform(patch("/api/v1/admin/accounts/2/status")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newStatus\":\"UNVERIFIED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("AUTH_INVALID_STATUS_TRANSITION"));
    }

    @Test
    void changeStatusReturns400WhenStatusNull() throws Exception {
        authenticateAsAdmin();
        doThrow(new AuthException(HttpStatus.BAD_REQUEST,
                        "AUTH_INVALID_REQUEST",
                        "Vui lòng chọn trạng thái."))
                .when(adminTaiKhoanService).capNhatTrangThai(eq(2L), anyLong(), any());

        mockMvc.perform(patch("/api/v1/admin/accounts/2/status")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_INVALID_REQUEST"));
    }

    // ----- phân quyền -----

    @Test
    void employerCannotReachAdminAccountsApi() throws Exception {
        authenticateAs(VaiTroTaiKhoan.EMPLOYER);

        mockMvc.perform(get("/api/v1/admin/accounts")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void candidateCannotReachAdminAccountsApi() throws Exception {
        authenticateAs(VaiTroTaiKhoan.CANDIDATE);

        mockMvc.perform(get("/api/v1/admin/accounts/1")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void missingTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/admin/accounts"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_UNAUTHORIZED"));
    }

    // ----- trợ giúp -----

    private void authenticateAsAdmin() {
        when(jwtService.parseAccessToken("token"))
                .thenReturn(jwt(VaiTroTaiKhoan.ADMIN));
        when(taiKhoanRepository.findById(1L))
                .thenReturn(Optional.of(account(VaiTroTaiKhoan.ADMIN)));
    }

    private void authenticateAs(VaiTroTaiKhoan role) {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt(role));
        when(taiKhoanRepository.findById(1L))
                .thenReturn(Optional.of(account(role)));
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

    private static AdminTaiKhoanListItemResponse item(Long accountId) {
        return new AdminTaiKhoanListItemResponse(
                accountId,
                "admin@example.com",
                VaiTroTaiKhoan.ADMIN,
                TrangThaiTaiKhoan.ACTIVE,
                OffsetDateTime.parse("2026-12-07T08:00:00Z"),
                OffsetDateTime.parse("2026-12-01T00:00:00Z"));
    }

    private static AdminTaiKhoanDetailResponse detail(Long accountId) {
        return new AdminTaiKhoanDetailResponse(
                accountId,
                "admin@example.com",
                VaiTroTaiKhoan.ADMIN,
                TrangThaiTaiKhoan.ACTIVE,
                OffsetDateTime.parse("2026-12-07T08:00:00Z"),
                OffsetDateTime.parse("2026-12-01T00:00:00Z"));
    }
}
