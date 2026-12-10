package vn.tuyendung.backend.auth.security;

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
import vn.tuyendung.backend.auth.controller.AuthController;
import vn.tuyendung.backend.auth.dto.CurrentUserResponse;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.service.AuthService;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.auth.service.PasswordService;
import vn.tuyendung.backend.auth.service.SessionService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class AuthorizationRulesTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private SessionService sessionService;

    @MockitoBean
    private PasswordService passwordService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void candidateCannotReachAdminApi() throws Exception {
        authenticateAs("1", "CANDIDATE", VaiTroTaiKhoan.CANDIDATE);

        mockMvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void employerCannotReachCandidateApi() throws Exception {
        authenticateAs("1", "EMPLOYER", VaiTroTaiKhoan.EMPLOYER);

        mockMvc.perform(get("/api/v1/candidates/me").header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void candidateCannotReachEmployerApi() throws Exception {
        authenticateAs("1", "CANDIDATE", VaiTroTaiKhoan.CANDIDATE);

        mockMvc.perform(get("/api/v1/employers/me/company").header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void adminPassesSecurityGate() throws Exception {
        authenticateAs("1", "ADMIN", VaiTroTaiKhoan.ADMIN);

        // Chưa có controller nào ở đường dẫn này: 404 nghĩa là request đã qua cửa phân quyền.
        mockMvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound());
    }

    @Test
    void lockedAccountGets403EvenWithValidToken() throws Exception {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(
                account(VaiTroTaiKhoan.CANDIDATE, TrangThaiTaiKhoan.LOCKED)
        ));

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_ACCOUNT_LOCKED"));
    }

    @Test
    void missingTokenGets401() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_UNAUTHORIZED"));
    }

    @Test
    void candidateCanReadOwnProfile() throws Exception {
        authenticateAs("1", "CANDIDATE", VaiTroTaiKhoan.CANDIDATE);
        when(sessionService.currentUser(any())).thenReturn(new CurrentUserResponse(
                1L,
                "user@example.com",
                VaiTroTaiKhoan.CANDIDATE,
                TrangThaiTaiKhoan.ACTIVE
        ));

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CANDIDATE"));
    }

    private void authenticateAs(String accountId, String tokenRole, VaiTroTaiKhoan roleInDatabase) {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt(accountId, tokenRole));
        when(taiKhoanRepository.findById(Long.valueOf(accountId))).thenReturn(Optional.of(
                account(roleInDatabase, TrangThaiTaiKhoan.ACTIVE)
        ));
    }

    private Jwt jwt(String subject, String role) {
        return Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(subject)
                .claim("email", "user@example.com")
                .claim("role", role)
                .build();
    }

    private TaiKhoan account(VaiTroTaiKhoan role, TrangThaiTaiKhoan status) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(1L);
        account.setEmail("user@example.com");
        account.setRole(role);
        account.setStatus(status);
        return account;
    }
}
