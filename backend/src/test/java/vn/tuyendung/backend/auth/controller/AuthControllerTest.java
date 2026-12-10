package vn.tuyendung.backend.auth.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.tuyendung.backend.auth.dto.CurrentUserResponse;
import vn.tuyendung.backend.auth.dto.LoginRequest;
import vn.tuyendung.backend.common.dto.MessageResponse;
import vn.tuyendung.backend.auth.dto.LogoutResponse;
import vn.tuyendung.backend.auth.dto.RefreshTokenRequest;
import vn.tuyendung.backend.auth.dto.RegisterRequest;
import vn.tuyendung.backend.auth.dto.RegisterResponse;
import vn.tuyendung.backend.auth.dto.TokenResponse;
import vn.tuyendung.backend.auth.dto.VerifyEmailResponse;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.auth.service.AuthService;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.auth.service.PasswordService;
import vn.tuyendung.backend.auth.service.SessionService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private SessionService sessionService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private PasswordService passwordService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @Test
    void registerReturnsCreated() throws Exception {
        when(authService.register(any(RegisterRequest.class))).thenReturn(new RegisterResponse(
                10L,
                "candidate@example.com",
                VaiTroTaiKhoan.CANDIDATE,
                TrangThaiTaiKhoan.UNVERIFIED,
                "Đăng ký thành công."
        ));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "candidate@example.com",
                                  "password": "MatKhau123",
                                  "confirmPassword": "MatKhau123",
                                  "role": "CANDIDATE",
                                  "consent": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountId").value(10))
                .andExpect(jsonPath("$.status").value("UNVERIFIED"));
    }

    @Test
    void registerRejectsMissingConsent() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "candidate@example.com",
                                  "password": "MatKhau123",
                                  "confirmPassword": "MatKhau123",
                                  "role": "CANDIDATE",
                                  "consent": false
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH_VALIDATION_ERROR"))
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    void registerRejectsShortPassword() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "candidate@example.com",
                                  "password": "1234567",
                                  "confirmPassword": "1234567",
                                  "role": "CANDIDATE",
                                  "consent": true
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH_VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details").isArray());
    }

    @Test
    void registerReturnsConflictForExistingEmail() throws Exception {
        when(authService.register(any(RegisterRequest.class))).thenThrow(new AuthException(
                HttpStatus.CONFLICT,
                "AUTH_EMAIL_ALREADY_EXISTS",
                "Email này đã được đăng ký."
        ));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "candidate@example.com",
                                  "password": "MatKhau123",
                                  "confirmPassword": "MatKhau123",
                                  "role": "CANDIDATE",
                                  "consent": true
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("AUTH_EMAIL_ALREADY_EXISTS"));
    }

    @Test
    void verifyEmailReturnsActiveAccount() throws Exception {
        when(authService.verifyEmail("raw-token")).thenReturn(new VerifyEmailResponse(
                10L,
                "candidate@example.com",
                TrangThaiTaiKhoan.ACTIVE,
                "Xác thực email thành công."
        ));

        mockMvc.perform(get("/api/v1/auth/verify-email").param("token", "raw-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.accountId").value(10));
    }

    @Test
    void verifyEmailRejectsMissingToken() throws Exception {
        mockMvc.perform(get("/api/v1/auth/verify-email"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH_INVALID_REQUEST"));
    }

    @Test
    void verifyEmailPostReturnsActiveAccount() throws Exception {
        when(authService.verifyEmail("raw-token")).thenReturn(new VerifyEmailResponse(
                10L,
                "candidate@example.com",
                TrangThaiTaiKhoan.ACTIVE,
                "Xác thực email thành công."
        ));

        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"raw-token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.accountId").value(10));
    }

    @Test
    void resendVerificationReturnsOk() throws Exception {
        when(authService.resendVerification("candidate@example.com"))
                .thenReturn(new MessageResponse("Đã gửi lại email xác thực. Vui lòng kiểm tra hộp thư của bạn."));

        mockMvc.perform(post("/api/v1/auth/resend-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"candidate@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Đã gửi lại email xác thực. Vui lòng kiểm tra hộp thư của bạn."));
    }

    @Test
    void loginReturnsTokens() throws Exception {
        when(sessionService.login(any(LoginRequest.class))).thenReturn(tokenResponse());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "candidate@example.com",
                                  "password": "MatKhau123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").value("access-token"))
                .andExpect(jsonPath("$.refreshToken").value("refresh-token"))
                .andExpect(jsonPath("$.accessTokenExpiresInSeconds").value(3600));
    }

    @Test
    void loginReturnsUnauthorizedForInvalidCredentials() throws Exception {
        when(sessionService.login(any(LoginRequest.class))).thenThrow(new AuthException(
                HttpStatus.UNAUTHORIZED,
                "AUTH_INVALID_CREDENTIALS",
                "Email hoặc mật khẩu không đúng."
        ));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "candidate@example.com",
                                  "password": "sai-mat-khau"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_INVALID_CREDENTIALS"));
    }

    @Test
    void refreshReturnsRotatedTokens() throws Exception {
        when(sessionService.refresh(any(RefreshTokenRequest.class))).thenReturn(tokenResponse());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "refreshToken": "old-refresh-token"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-token"))
                .andExpect(jsonPath("$.refreshToken").value("refresh-token"));
    }

    @Test
    void logoutReturnsOk() throws Exception {
        when(sessionService.logout("refresh-token"))
                .thenReturn(new LogoutResponse("Đăng xuất thành công."));

        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "refreshToken": "refresh-token"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Đăng xuất thành công."));
    }

    @Test
    void meReturnsCurrentUser() throws Exception {
        AuthenticatedUser principal = new AuthenticatedUser(
                10L,
                "candidate@example.com",
                VaiTroTaiKhoan.CANDIDATE
        );
        when(sessionService.currentUser(any())).thenReturn(new CurrentUserResponse(
                10L,
                "candidate@example.com",
                VaiTroTaiKhoan.CANDIDATE,
                TrangThaiTaiKhoan.ACTIVE
        ));

        mockMvc.perform(get("/api/v1/auth/me")
                        .with(authentication(new UsernamePasswordAuthenticationToken(
                                principal,
                                null,
                                List.of()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("candidate@example.com"))
                .andExpect(jsonPath("$.role").value("CANDIDATE"));
    }

    @Test
    void forgotPasswordReturnsOkWithoutRevealingAccountExistence() throws Exception {
        when(passwordService.forgotPassword(any())).thenReturn(new MessageResponse(
                "Nếu email đã đăng ký, chúng tôi đã gửi liên kết đặt lại mật khẩu vào hộp thư của bạn."
        ));

        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "nobody@example.com"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "Nếu email đã đăng ký, chúng tôi đã gửi liên kết đặt lại mật khẩu vào hộp thư của bạn."
                ));
    }

    @Test
    void forgotPasswordRejectsInvalidEmail() throws Exception {
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "khong-phai-email"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH_VALIDATION_ERROR"));
    }

    @Test
    void resetPasswordReturnsOk() throws Exception {
        when(passwordService.resetPassword(any())).thenReturn(new MessageResponse(
                "Đặt lại mật khẩu thành công. Bạn có thể đăng nhập bằng mật khẩu mới."
        ));

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "raw-token",
                                  "newPassword": "MatKhauMoi123",
                                  "confirmPassword": "MatKhauMoi123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "Đặt lại mật khẩu thành công. Bạn có thể đăng nhập bằng mật khẩu mới."
                ));
    }

    @Test
    void resetPasswordRejectsMissingToken() throws Exception {
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "newPassword": "MatKhauMoi123",
                                  "confirmPassword": "MatKhauMoi123"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH_VALIDATION_ERROR"));
    }

    @Test
    void changePasswordReturnsOk() throws Exception {
        AuthenticatedUser principal = new AuthenticatedUser(
                10L,
                "candidate@example.com",
                VaiTroTaiKhoan.CANDIDATE
        );
        when(passwordService.changePassword(any(), any())).thenReturn(new MessageResponse(
                "Đổi mật khẩu thành công. Vui lòng đăng nhập lại trên các thiết bị khác."
        ));

        mockMvc.perform(put("/api/v1/auth/password")
                        .with(authentication(new UsernamePasswordAuthenticationToken(
                                principal,
                                null,
                                List.of()
                        )))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "MatKhauCu123",
                                  "newPassword": "MatKhauMoi123",
                                  "confirmPassword": "MatKhauMoi123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "Đổi mật khẩu thành công. Vui lòng đăng nhập lại trên các thiết bị khác."
                ));
    }

    @Test
    void changePasswordRejectsShortNewPassword() throws Exception {
        mockMvc.perform(put("/api/v1/auth/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "MatKhauCu123",
                                  "newPassword": "1234567",
                                  "confirmPassword": "1234567"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH_VALIDATION_ERROR"));
    }

    @Test
    void unhandledExceptionReturns500WithTraceId() throws Exception {
        when(authService.resendVerification("boom@example.com"))
                .thenThrow(new RuntimeException("unexpected"));

        mockMvc.perform(post("/api/v1/auth/resend-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"boom@example.com\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    private TokenResponse tokenResponse() {
        return new TokenResponse(
                10L,
                "candidate@example.com",
                VaiTroTaiKhoan.CANDIDATE,
                TrangThaiTaiKhoan.ACTIVE,
                "Bearer",
                "access-token",
                3600,
                "refresh-token",
                2592000
        );
    }
}
