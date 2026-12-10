package vn.tuyendung.backend.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tuyendung.backend.auth.dto.ChangePasswordRequest;
import vn.tuyendung.backend.auth.dto.ForgotPasswordRequest;
import vn.tuyendung.backend.common.dto.MessageResponse;
import vn.tuyendung.backend.auth.dto.ResetPasswordRequest;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.RefreshTokenRepository;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;

import java.time.OffsetDateTime;
import java.util.Locale;
import vn.tuyendung.backend.common.service.MailService;

@Service
public class PasswordService {

    private static final Logger log = LoggerFactory.getLogger(PasswordService.class);

    private static final String FORGOT_MESSAGE =
            "Nếu email đã đăng ký, chúng tôi đã gửi liên kết đặt lại mật khẩu vào hộp thư của bạn.";

    private final TaiKhoanRepository taiKhoanRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final MailService mailService;
    private final long resetTokenTtlMinutes;

    public PasswordService(
            TaiKhoanRepository taiKhoanRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            TokenService tokenService,
            MailService mailService,
            @Value("${app.reset-token-ttl-minutes}") long resetTokenTtlMinutes
    ) {
        this.taiKhoanRepository = taiKhoanRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.mailService = mailService;
        this.resetTokenTtlMinutes = resetTokenTtlMinutes;
    }

    @Transactional
    public MessageResponse forgotPassword(ForgotPasswordRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        taiKhoanRepository.findByEmailIgnoreCase(email).ifPresent(account -> {
            if (account.getStatus() == TrangThaiTaiKhoan.LOCKED) {
                return;
            }

            String rawToken = tokenService.generateRawToken();
            account.setResetToken(tokenService.sha256Hex(rawToken));
            account.setResetExpiresAt(OffsetDateTime.now().plusMinutes(resetTokenTtlMinutes));
            taiKhoanRepository.save(account);

            try {
                mailService.sendPasswordResetEmail(account.getEmail(), rawToken);
            }
            catch (RuntimeException exception) {
                log.error("Không gửi được email đặt lại mật khẩu cho {}", account.getEmail(), exception);
            }
        });

        return new MessageResponse(FORGOT_MESSAGE);
    }

    @Transactional
    public MessageResponse resetPassword(ResetPasswordRequest request) {
        ensurePasswordConfirmed(request.newPassword(), request.confirmPassword());

        String tokenHash = tokenService.sha256Hex(request.token().trim());
        TaiKhoan account = taiKhoanRepository.findByResetToken(tokenHash)
                .orElseThrow(this::invalidResetToken);

        ensureNotLocked(account);

        OffsetDateTime now = OffsetDateTime.now();
        if (account.getResetExpiresAt() == null || !account.getResetExpiresAt().isAfter(now)) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "AUTH_RESET_TOKEN_EXPIRED",
                    "Liên kết đặt lại mật khẩu đã hết hạn. Vui lòng yêu cầu lại."
            );
        }

        account.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        account.setResetToken(null);
        account.setResetExpiresAt(null);
        taiKhoanRepository.save(account);

        refreshTokenRepository.revokeAllActiveByAccountId(account.getAccountId(), now);

        return new MessageResponse("Đặt lại mật khẩu thành công. Bạn có thể đăng nhập bằng mật khẩu mới.");
    }

    @Transactional
    public MessageResponse changePassword(AuthenticatedUser principal, ChangePasswordRequest request) {
        ensurePasswordConfirmed(request.newPassword(), request.confirmPassword());

        TaiKhoan account = taiKhoanRepository.findById(principal.accountId())
                .orElseThrow(() -> new AuthException(
                        HttpStatus.UNAUTHORIZED,
                        "AUTH_UNAUTHORIZED",
                        "Phiên đăng nhập không hợp lệ."
                ));

        ensureNotLocked(account);

        if (!passwordEncoder.matches(request.currentPassword(), account.getPasswordHash())) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "AUTH_WRONG_CURRENT_PASSWORD",
                    "Mật khẩu hiện tại không đúng."
            );
        }

        account.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        taiKhoanRepository.save(account);

        refreshTokenRepository.revokeAllActiveByAccountId(account.getAccountId(), OffsetDateTime.now());

        return new MessageResponse(
                "Đổi mật khẩu thành công. Vui lòng đăng nhập lại trên các thiết bị khác."
        );
    }

    private void ensurePasswordConfirmed(String password, String confirmPassword) {
        if (!password.equals(confirmPassword)) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "AUTH_PASSWORD_MISMATCH",
                    "Mật khẩu nhập lại không khớp."
            );
        }
    }

    private void ensureNotLocked(TaiKhoan account) {
        if (account.getStatus() == TrangThaiTaiKhoan.LOCKED) {
            throw new AuthException(
                    HttpStatus.FORBIDDEN,
                    "AUTH_ACCOUNT_LOCKED",
                    "Tài khoản đã bị khóa. Vui lòng liên hệ quản trị viên."
            );
        }
    }

    private AuthException invalidResetToken() {
        return new AuthException(
                HttpStatus.BAD_REQUEST,
                "AUTH_INVALID_RESET_TOKEN",
                "Liên kết đặt lại mật khẩu không hợp lệ. Vui lòng yêu cầu lại."
        );
    }
}
