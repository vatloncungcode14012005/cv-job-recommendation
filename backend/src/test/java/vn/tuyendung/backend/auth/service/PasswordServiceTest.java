package vn.tuyendung.backend.auth.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.tuyendung.backend.auth.dto.ChangePasswordRequest;
import vn.tuyendung.backend.auth.dto.ForgotPasswordRequest;
import vn.tuyendung.backend.auth.dto.ResetPasswordRequest;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.RefreshTokenRepository;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;

import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import vn.tuyendung.backend.common.service.MailService;

@ExtendWith(MockitoExtension.class)
class PasswordServiceTest {

    private static final String FORGOT_MESSAGE =
            "Nếu email đã đăng ký, chúng tôi đã gửi liên kết đặt lại mật khẩu vào hộp thư của bạn.";

    @Mock
    private TaiKhoanRepository taiKhoanRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenService tokenService;

    @Mock
    private MailService mailService;

    private PasswordService passwordService;

    @BeforeEach
    void setUp() {
        passwordService = new PasswordService(
                taiKhoanRepository,
                refreshTokenRepository,
                passwordEncoder,
                tokenService,
                mailService,
                60
        );
    }

    // ------------------------------------------------------------------
    // Quên mật khẩu
    // ------------------------------------------------------------------

    @Test
    void forgotPasswordCreatesResetTokenAndSendsEmail() {
        TaiKhoan account = account(TrangThaiTaiKhoan.ACTIVE);
        when(taiKhoanRepository.findByEmailIgnoreCase("candidate@example.com"))
                .thenReturn(Optional.of(account));
        when(tokenService.generateRawToken()).thenReturn("raw-token");
        when(tokenService.sha256Hex("raw-token")).thenReturn("hashed-token");
        when(taiKhoanRepository.save(account)).thenReturn(account);

        var response = passwordService.forgotPassword(new ForgotPasswordRequest(" Candidate@Example.com "));

        assertThat(account.getResetToken()).isEqualTo("hashed-token");
        assertThat(account.getResetExpiresAt()).isAfter(OffsetDateTime.now().plusMinutes(59));
        verify(mailService).sendPasswordResetEmail("candidate@example.com", "raw-token");
        assertThat(response.message()).isEqualTo(FORGOT_MESSAGE);
    }

    @Test
    void forgotPasswordReturnsSameMessageForUnknownEmail() {
        when(taiKhoanRepository.findByEmailIgnoreCase("nobody@example.com"))
                .thenReturn(Optional.empty());

        var response = passwordService.forgotPassword(new ForgotPasswordRequest("nobody@example.com"));

        assertThat(response.message()).isEqualTo(FORGOT_MESSAGE);
        verifyNoInteractions(tokenService, mailService);
        verify(taiKhoanRepository, never()).save(any(TaiKhoan.class));
    }

    @Test
    void forgotPasswordSkipsLockedAccount() {
        when(taiKhoanRepository.findByEmailIgnoreCase("candidate@example.com"))
                .thenReturn(Optional.of(account(TrangThaiTaiKhoan.LOCKED)));

        var response = passwordService.forgotPassword(new ForgotPasswordRequest("candidate@example.com"));

        assertThat(response.message()).isEqualTo(FORGOT_MESSAGE);
        verifyNoInteractions(tokenService, mailService);
        verify(taiKhoanRepository, never()).save(any(TaiKhoan.class));
    }

    @Test
    void forgotPasswordStillSucceedsWhenMailFails() {
        TaiKhoan account = account(TrangThaiTaiKhoan.ACTIVE);
        when(taiKhoanRepository.findByEmailIgnoreCase("candidate@example.com"))
                .thenReturn(Optional.of(account));
        when(tokenService.generateRawToken()).thenReturn("raw-token");
        when(tokenService.sha256Hex("raw-token")).thenReturn("hashed-token");
        when(taiKhoanRepository.save(account)).thenReturn(account);
        doThrow(new RuntimeException("SMTP down"))
                .when(mailService).sendPasswordResetEmail(any(), any());

        var response = passwordService.forgotPassword(new ForgotPasswordRequest("candidate@example.com"));

        assertThat(response.message()).isEqualTo(FORGOT_MESSAGE);
        assertThat(account.getResetToken()).isEqualTo("hashed-token");
        verify(taiKhoanRepository).save(account);
    }

    // ------------------------------------------------------------------
    // Đặt lại mật khẩu
    // ------------------------------------------------------------------

    @Test
    void resetPasswordUpdatesHashAndRevokesSessions() {
        TaiKhoan account = account(TrangThaiTaiKhoan.ACTIVE);
        account.setResetToken("hashed-token");
        account.setResetExpiresAt(OffsetDateTime.now().plusMinutes(30));

        when(tokenService.sha256Hex("raw-token")).thenReturn("hashed-token");
        when(taiKhoanRepository.findByResetToken("hashed-token")).thenReturn(Optional.of(account));
        when(passwordEncoder.encode("MatKhauMoi123")).thenReturn("new-bcrypt-hash");
        when(taiKhoanRepository.save(account)).thenReturn(account);

        var response = passwordService.resetPassword(
                new ResetPasswordRequest(" raw-token ", "MatKhauMoi123", "MatKhauMoi123")
        );

        assertThat(account.getPasswordHash()).isEqualTo("new-bcrypt-hash");
        assertThat(account.getResetToken()).isNull();
        assertThat(account.getResetExpiresAt()).isNull();
        assertThat(response.message()).contains("Đặt lại mật khẩu thành công");
        verify(taiKhoanRepository).save(account);
        verify(refreshTokenRepository).revokeAllActiveByAccountId(
                org.mockito.ArgumentMatchers.eq(10L),
                any(OffsetDateTime.class)
        );
    }

    @Test
    void resetPasswordRejectsExpiredToken() {
        TaiKhoan account = account(TrangThaiTaiKhoan.ACTIVE);
        account.setResetExpiresAt(OffsetDateTime.now().minusMinutes(1));

        when(tokenService.sha256Hex("raw-token")).thenReturn("hashed-token");
        when(taiKhoanRepository.findByResetToken("hashed-token")).thenReturn(Optional.of(account));

        AuthException exception = catchThrowableOfType(
                () -> passwordService.resetPassword(
                        new ResetPasswordRequest("raw-token", "MatKhauMoi123", "MatKhauMoi123")
                ),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_RESET_TOKEN_EXPIRED");
        assertThat(account.getPasswordHash()).isEqualTo("bcrypt-hash");
        verify(taiKhoanRepository, never()).save(any(TaiKhoan.class));
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void resetPasswordRejectsUnknownToken() {
        when(tokenService.sha256Hex("raw-token")).thenReturn("hashed-token");
        when(taiKhoanRepository.findByResetToken("hashed-token")).thenReturn(Optional.empty());

        AuthException exception = catchThrowableOfType(
                () -> passwordService.resetPassword(
                        new ResetPasswordRequest("raw-token", "MatKhauMoi123", "MatKhauMoi123")
                ),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_INVALID_RESET_TOKEN");
        verify(taiKhoanRepository, never()).save(any(TaiKhoan.class));
    }

    @Test
    void resetPasswordRejectsLockedAccount() {
        TaiKhoan account = account(TrangThaiTaiKhoan.LOCKED);
        account.setResetExpiresAt(OffsetDateTime.now().plusMinutes(30));

        when(tokenService.sha256Hex("raw-token")).thenReturn("hashed-token");
        when(taiKhoanRepository.findByResetToken("hashed-token")).thenReturn(Optional.of(account));

        AuthException exception = catchThrowableOfType(
                () -> passwordService.resetPassword(
                        new ResetPasswordRequest("raw-token", "MatKhauMoi123", "MatKhauMoi123")
                ),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_ACCOUNT_LOCKED");
        verify(taiKhoanRepository, never()).save(any(TaiKhoan.class));
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void resetPasswordRejectsMismatchedConfirmation() {
        AuthException exception = catchThrowableOfType(
                () -> passwordService.resetPassword(
                        new ResetPasswordRequest("raw-token", "MatKhauMoi123", "MatKhauMoi456")
                ),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_PASSWORD_MISMATCH");
        verifyNoInteractions(taiKhoanRepository, refreshTokenRepository, tokenService, mailService);
    }

    // ------------------------------------------------------------------
    // Đổi mật khẩu
    // ------------------------------------------------------------------

    @Test
    void changePasswordUpdatesHashAndRevokesSessions() {
        TaiKhoan account = account(TrangThaiTaiKhoan.ACTIVE);
        when(taiKhoanRepository.findById(10L)).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("MatKhauCu123", "bcrypt-hash")).thenReturn(true);
        when(passwordEncoder.encode("MatKhauMoi123")).thenReturn("new-bcrypt-hash");
        when(taiKhoanRepository.save(account)).thenReturn(account);

        var response = passwordService.changePassword(
                principal(),
                new ChangePasswordRequest("MatKhauCu123", "MatKhauMoi123", "MatKhauMoi123")
        );

        assertThat(account.getPasswordHash()).isEqualTo("new-bcrypt-hash");
        assertThat(response.message()).contains("Đổi mật khẩu thành công");
        verify(taiKhoanRepository).save(account);
        verify(refreshTokenRepository).revokeAllActiveByAccountId(
                org.mockito.ArgumentMatchers.eq(10L),
                any(OffsetDateTime.class)
        );
    }

    @Test
    void changePasswordRejectsWrongCurrentPassword() {
        TaiKhoan account = account(TrangThaiTaiKhoan.ACTIVE);
        when(taiKhoanRepository.findById(10L)).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("SaiMatKhau", "bcrypt-hash")).thenReturn(false);

        AuthException exception = catchThrowableOfType(
                () -> passwordService.changePassword(
                        principal(),
                        new ChangePasswordRequest("SaiMatKhau", "MatKhauMoi123", "MatKhauMoi123")
                ),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_WRONG_CURRENT_PASSWORD");
        assertThat(account.getPasswordHash()).isEqualTo("bcrypt-hash");
        verify(taiKhoanRepository, never()).save(any(TaiKhoan.class));
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void changePasswordRejectsMismatchedConfirmation() {
        AuthException exception = catchThrowableOfType(
                () -> passwordService.changePassword(
                        principal(),
                        new ChangePasswordRequest("MatKhauCu123", "MatKhauMoi123", "MatKhauMoi456")
                ),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_PASSWORD_MISMATCH");
        verifyNoInteractions(taiKhoanRepository, refreshTokenRepository, mailService);
    }

    @Test
    void changePasswordRejectsLockedAccount() {
        TaiKhoan account = account(TrangThaiTaiKhoan.LOCKED);
        when(taiKhoanRepository.findById(10L)).thenReturn(Optional.of(account));

        AuthException exception = catchThrowableOfType(
                () -> passwordService.changePassword(
                        principal(),
                        new ChangePasswordRequest("MatKhauCu123", "MatKhauMoi123", "MatKhauMoi123")
                ),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_ACCOUNT_LOCKED");
        verify(taiKhoanRepository, never()).save(any(TaiKhoan.class));
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void changePasswordRejectsUnknownAccount() {
        when(taiKhoanRepository.findById(10L)).thenReturn(Optional.empty());

        AuthException exception = catchThrowableOfType(
                () -> passwordService.changePassword(
                        principal(),
                        new ChangePasswordRequest("MatKhauCu123", "MatKhauMoi123", "MatKhauMoi123")
                ),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_UNAUTHORIZED");
        verifyNoInteractions(refreshTokenRepository);
    }

    private AuthenticatedUser principal() {
        return new AuthenticatedUser(10L, "candidate@example.com", VaiTroTaiKhoan.CANDIDATE);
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
