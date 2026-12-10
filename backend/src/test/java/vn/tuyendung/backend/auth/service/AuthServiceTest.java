package vn.tuyendung.backend.auth.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.tuyendung.backend.auth.dto.RegisterRequest;
import vn.tuyendung.backend.auth.dto.RegisterResponse;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;

import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import vn.tuyendung.backend.common.service.MailService;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private TaiKhoanRepository taiKhoanRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenService tokenService;

    @Mock
    private MailService mailService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(taiKhoanRepository, passwordEncoder, tokenService, mailService, 24);
    }

    @Test
    void registerCreatesUnverifiedAccountAndSendsEmail() {
        when(taiKhoanRepository.existsByEmailIgnoreCase("candidate@example.com")).thenReturn(false);
        when(tokenService.generateRawToken()).thenReturn("raw-token");
        when(tokenService.sha256Hex("raw-token")).thenReturn("hashed-token");
        when(passwordEncoder.encode("MatKhau123")).thenReturn("bcrypt-hash");
        when(taiKhoanRepository.saveAndFlush(any(TaiKhoan.class))).thenAnswer(invocation -> {
            TaiKhoan account = invocation.getArgument(0);
            account.setAccountId(10L);
            return account;
        });

        RegisterResponse response = authService.register(request(
                " Candidate@Example.com ",
                "MatKhau123",
                "MatKhau123",
                VaiTroTaiKhoan.CANDIDATE,
                true
        ));

        ArgumentCaptor<TaiKhoan> captor = ArgumentCaptor.forClass(TaiKhoan.class);
        verify(taiKhoanRepository).saveAndFlush(captor.capture());
        TaiKhoan saved = captor.getValue();

        assertThat(saved.getEmail()).isEqualTo("candidate@example.com");
        assertThat(saved.getPasswordHash()).isEqualTo("bcrypt-hash");
        assertThat(saved.getRole()).isEqualTo(VaiTroTaiKhoan.CANDIDATE);
        assertThat(saved.getStatus()).isEqualTo(TrangThaiTaiKhoan.UNVERIFIED);
        assertThat(saved.getConsentAt()).isNotNull();
        assertThat(saved.getVerifyToken()).isEqualTo("hashed-token");
        assertThat(saved.getVerifyExpiresAt()).isAfter(OffsetDateTime.now().plusHours(23));

        verify(mailService).sendVerificationEmail("candidate@example.com", "raw-token");
        assertThat(response.accountId()).isEqualTo(10L);
        assertThat(response.status()).isEqualTo(TrangThaiTaiKhoan.UNVERIFIED);
    }

    @Test
    void registerRejectsMissingConsent() {
        AuthException exception = catchThrowableOfType(
                () -> authService.register(request(
                        "candidate@example.com",
                        "MatKhau123",
                        "MatKhau123",
                        VaiTroTaiKhoan.CANDIDATE,
                        false
                )),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_CONSENT_REQUIRED");
        verifyNoInteractions(taiKhoanRepository, tokenService, mailService);
    }

    @Test
    void registerRejectsAdminRole() {
        AuthException exception = catchThrowableOfType(
                () -> authService.register(request(
                        "admin@example.com",
                        "MatKhau123",
                        "MatKhau123",
                        VaiTroTaiKhoan.ADMIN,
                        true
                )),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_INVALID_ROLE");
        verifyNoInteractions(taiKhoanRepository, tokenService, mailService);
    }

    @Test
    void registerRejectsPasswordMismatch() {
        AuthException exception = catchThrowableOfType(
                () -> authService.register(request(
                        "candidate@example.com",
                        "MatKhau123",
                        "MatKhau456",
                        VaiTroTaiKhoan.CANDIDATE,
                        true
                )),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_PASSWORD_MISMATCH");
        verifyNoInteractions(taiKhoanRepository, tokenService, mailService);
    }

    @Test
    void verifyEmailActivatesAccountAndClearsToken() {
        TaiKhoan account = account(TrangThaiTaiKhoan.UNVERIFIED);
        account.setVerifyToken("hashed-token");
        account.setVerifyExpiresAt(OffsetDateTime.now().plusHours(1));

        when(tokenService.sha256Hex("raw-token")).thenReturn("hashed-token");
        when(taiKhoanRepository.findByVerifyToken("hashed-token")).thenReturn(Optional.of(account));
        when(taiKhoanRepository.save(account)).thenReturn(account);

        var response = authService.verifyEmail("raw-token");

        assertThat(account.getStatus()).isEqualTo(TrangThaiTaiKhoan.ACTIVE);
        assertThat(account.getVerifyToken()).isNull();
        assertThat(account.getVerifyExpiresAt()).isNull();
        assertThat(response.status()).isEqualTo(TrangThaiTaiKhoan.ACTIVE);
        verify(taiKhoanRepository).save(account);
    }

    @Test
    void verifyEmailRejectsInvalidToken() {
        when(tokenService.sha256Hex("raw-token")).thenReturn("hashed-token");
        when(taiKhoanRepository.findByVerifyToken("hashed-token")).thenReturn(Optional.empty());

        AuthException exception = catchThrowableOfType(
                () -> authService.verifyEmail("raw-token"),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_INVALID_VERIFY_TOKEN");
        verify(taiKhoanRepository, never()).save(any(TaiKhoan.class));
    }

    @Test
    void verifyEmailRejectsExpiredToken() {
        TaiKhoan account = account(TrangThaiTaiKhoan.UNVERIFIED);
        account.setVerifyExpiresAt(OffsetDateTime.now().minusMinutes(1));

        when(tokenService.sha256Hex("raw-token")).thenReturn("hashed-token");
        when(taiKhoanRepository.findByVerifyToken("hashed-token")).thenReturn(Optional.of(account));

        AuthException exception = catchThrowableOfType(
                () -> authService.verifyEmail("raw-token"),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_VERIFY_TOKEN_EXPIRED");
        verify(taiKhoanRepository, never()).save(any(TaiKhoan.class));
    }

    @Test
    void verifyEmailRejectsLockedAccount() {
        TaiKhoan account = account(TrangThaiTaiKhoan.LOCKED);
        account.setVerifyExpiresAt(OffsetDateTime.now().plusHours(1));

        when(tokenService.sha256Hex("raw-token")).thenReturn("hashed-token");
        when(taiKhoanRepository.findByVerifyToken("hashed-token")).thenReturn(Optional.of(account));

        AuthException exception = catchThrowableOfType(
                () -> authService.verifyEmail("raw-token"),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_ACCOUNT_LOCKED");
        verify(taiKhoanRepository, never()).save(any(TaiKhoan.class));
    }

    @Test
    void registerRejectsExistingEmail() {
        when(taiKhoanRepository.existsByEmailIgnoreCase(anyString())).thenReturn(true);

        AuthException exception = catchThrowableOfType(
                () -> authService.register(request(
                        "candidate@example.com",
                        "MatKhau123",
                        "MatKhau123",
                        VaiTroTaiKhoan.CANDIDATE,
                        true
                )),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_EMAIL_ALREADY_EXISTS");
        verify(taiKhoanRepository, never()).saveAndFlush(any(TaiKhoan.class));
        verifyNoInteractions(tokenService, mailService);
    }

    @Test
    void resendVerificationIssuesFreshTokenWhenUnverified() {
        TaiKhoan unverified = account(TrangThaiTaiKhoan.UNVERIFIED);
        when(taiKhoanRepository.findByEmailIgnoreCase("candidate@example.com"))
                .thenReturn(Optional.of(unverified));
        when(tokenService.generateRawToken()).thenReturn("fresh-raw");
        when(tokenService.sha256Hex("fresh-raw")).thenReturn("fresh-hash");

        var response = authService.resendVerification(" Candidate@Example.com ");

        assertThat(response.message()).contains("gửi lại");
        assertThat(unverified.getVerifyToken()).isEqualTo("fresh-hash");
        assertThat(unverified.getVerifyExpiresAt()).isAfter(OffsetDateTime.now().plusHours(23));
        verify(taiKhoanRepository).save(unverified);
        verify(mailService).sendVerificationEmail("candidate@example.com", "fresh-raw");
    }

    @Test
    void resendVerificationDoesNotSendEmailWhenAlreadyActive() {
        TaiKhoan active = account(TrangThaiTaiKhoan.ACTIVE);
        when(taiKhoanRepository.findByEmailIgnoreCase("candidate@example.com"))
                .thenReturn(Optional.of(active));

        var response = authService.resendVerification("candidate@example.com");

        assertThat(response.message()).contains("gửi lại");
        verify(taiKhoanRepository, never()).save(any(TaiKhoan.class));
        verifyNoInteractions(tokenService, mailService);
    }

    private RegisterRequest request(
            String email,
            String password,
            String confirmPassword,
            VaiTroTaiKhoan role,
            boolean consent
    ) {
        return new RegisterRequest(email, password, confirmPassword, role, consent);
    }

    private TaiKhoan account(TrangThaiTaiKhoan status) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(10L);
        account.setEmail("candidate@example.com");
        account.setPasswordHash("bcrypt-hash");
        account.setRole(VaiTroTaiKhoan.CANDIDATE);
        account.setStatus(status);
        return account;
    }
}
