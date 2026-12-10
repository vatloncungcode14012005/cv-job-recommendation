package vn.tuyendung.backend.auth.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.tuyendung.backend.auth.dto.ChangePasswordRequest;
import vn.tuyendung.backend.auth.dto.CurrentUserResponse;
import vn.tuyendung.backend.auth.dto.ForgotPasswordRequest;
import vn.tuyendung.backend.auth.dto.LoginRequest;
import vn.tuyendung.backend.auth.dto.LogoutRequest;
import vn.tuyendung.backend.auth.dto.LogoutResponse;
import vn.tuyendung.backend.common.dto.MessageResponse;
import vn.tuyendung.backend.auth.dto.RefreshTokenRequest;
import vn.tuyendung.backend.auth.dto.RegisterRequest;
import vn.tuyendung.backend.auth.dto.RegisterResponse;
import vn.tuyendung.backend.auth.dto.ResendVerificationRequest;
import vn.tuyendung.backend.auth.dto.ResetPasswordRequest;
import vn.tuyendung.backend.auth.dto.TokenResponse;
import vn.tuyendung.backend.auth.dto.VerifyEmailRequest;
import vn.tuyendung.backend.auth.dto.VerifyEmailResponse;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.auth.service.AuthService;
import vn.tuyendung.backend.auth.service.PasswordService;
import vn.tuyendung.backend.auth.service.SessionService;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final SessionService sessionService;
    private final PasswordService passwordService;

    public AuthController(
            AuthService authService,
            SessionService sessionService,
            PasswordService passwordService
    ) {
        this.authService = authService;
        this.sessionService = sessionService;
        this.passwordService = passwordService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @GetMapping("/verify-email")
    public VerifyEmailResponse verifyEmail(@RequestParam("token") String token) {
        return authService.verifyEmail(token);
    }

    @PostMapping("/verify-email")
    public VerifyEmailResponse verifyEmailPost(@Valid @RequestBody VerifyEmailRequest request) {
        return authService.verifyEmail(request.token());
    }

    @PostMapping("/resend-verification")
    public MessageResponse resendVerification(@Valid @RequestBody ResendVerificationRequest request) {
        return authService.resendVerification(request.email());
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return sessionService.login(request);
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return sessionService.refresh(request);
    }

    @PostMapping("/logout")
    public LogoutResponse logout(@Valid @RequestBody LogoutRequest request) {
        return sessionService.logout(request.refreshToken());
    }

    @GetMapping("/me")
    public CurrentUserResponse me(@AuthenticationPrincipal AuthenticatedUser principal) {
        return sessionService.currentUser(principal);
    }

    @PostMapping("/forgot-password")
    public MessageResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return passwordService.forgotPassword(request);
    }

    @PostMapping("/reset-password")
    public MessageResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return passwordService.resetPassword(request);
    }

    @PutMapping("/password")
    public MessageResponse changePassword(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        return passwordService.changePassword(principal, request);
    }
}
