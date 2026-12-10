package vn.tuyendung.backend.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tuyendung.backend.common.dto.MessageResponse;
import vn.tuyendung.backend.auth.dto.RegisterRequest;
import vn.tuyendung.backend.auth.dto.RegisterResponse;
import vn.tuyendung.backend.auth.dto.VerifyEmailResponse;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;

import java.time.OffsetDateTime;
import java.util.Locale;
import vn.tuyendung.backend.common.service.MailService;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final TaiKhoanRepository taiKhoanRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final MailService mailService;
    private final long verifyTokenTtlHours;

    public AuthService(
            TaiKhoanRepository taiKhoanRepository,
            PasswordEncoder passwordEncoder,
            TokenService tokenService,
            MailService mailService,
            @Value("${app.verify-token-ttl-hours}") long verifyTokenTtlHours
    ) {
        this.taiKhoanRepository = taiKhoanRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.mailService = mailService;
        this.verifyTokenTtlHours = verifyTokenTtlHours;
    }

    @Transactional
    public VerifyEmailResponse verifyEmail(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw invalidVerifyToken();
        }

        String tokenHash = tokenService.sha256Hex(rawToken.trim());
        TaiKhoan account = taiKhoanRepository.findByVerifyToken(tokenHash)
                .orElseThrow(this::invalidVerifyToken);

        if (account.getStatus() == TrangThaiTaiKhoan.LOCKED) {
            throw new AuthException(
                    HttpStatus.FORBIDDEN,
                    "AUTH_ACCOUNT_LOCKED",
                    "Tài khoản đã bị khóa. Vui lòng liên hệ quản trị viên."
            );
        }

        OffsetDateTime now = OffsetDateTime.now();
        if (account.getVerifyExpiresAt() == null || !account.getVerifyExpiresAt().isAfter(now)) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "AUTH_VERIFY_TOKEN_EXPIRED",
                    "Liên kết xác thực đã hết hạn. Vui lòng yêu cầu gửi lại email."
            );
        }

        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        account.setVerifyToken(null);
        account.setVerifyExpiresAt(null);
        taiKhoanRepository.save(account);

        return new VerifyEmailResponse(
                account.getAccountId(),
                account.getEmail(),
                account.getStatus(),
                "Xác thực email thành công. Bạn có thể đăng nhập."
        );
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        if (!Boolean.TRUE.equals(request.consent())) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "AUTH_CONSENT_REQUIRED",
                    "Vui lòng đồng ý xử lý dữ liệu cá nhân trước khi đăng ký."
            );
        }

        if (request.role() == VaiTroTaiKhoan.ADMIN) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "AUTH_INVALID_ROLE",
                    "Không thể đăng ký tài khoản quản trị viên."
            );
        }

        if (!request.password().equals(request.confirmPassword())) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "AUTH_PASSWORD_MISMATCH",
                    "Mật khẩu nhập lại không khớp."
            );
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (taiKhoanRepository.existsByEmailIgnoreCase(email)) {
            throw new AuthException(
                    HttpStatus.CONFLICT,
                    "AUTH_EMAIL_ALREADY_EXISTS",
                    "Email này đã được đăng ký. Hãy đăng nhập hoặc dùng quên mật khẩu."
            );
        }

        String rawToken = tokenService.generateRawToken();
        OffsetDateTime now = OffsetDateTime.now();

        TaiKhoan taiKhoan = new TaiKhoan();
        taiKhoan.setEmail(email);
        taiKhoan.setPasswordHash(passwordEncoder.encode(request.password()));
        taiKhoan.setRole(request.role());
        taiKhoan.setStatus(TrangThaiTaiKhoan.UNVERIFIED);
        taiKhoan.setConsentAt(now);
        taiKhoan.setVerifyToken(tokenService.sha256Hex(rawToken));
        taiKhoan.setVerifyExpiresAt(now.plusHours(verifyTokenTtlHours));

        TaiKhoan saved;
        try {
            saved = taiKhoanRepository.saveAndFlush(taiKhoan);
        }
        catch (DataIntegrityViolationException exception) {
            throw new AuthException(
                    HttpStatus.CONFLICT,
                    "AUTH_EMAIL_ALREADY_EXISTS",
                    "Email này đã được đăng ký. Hãy đăng nhập hoặc dùng quên mật khẩu."
            );
        }

        try {
            mailService.sendVerificationEmail(email, rawToken);
        }
        catch (RuntimeException exception) {
            log.error("Không gửi được email xác thực cho {}", email, exception);
        }

        return new RegisterResponse(
                saved.getAccountId(),
                saved.getEmail(),
                saved.getRole(),
                saved.getStatus(),
                "Đăng ký thành công. Vui lòng kiểm tra email để xác thực."
        );
    }

    @Transactional
    public MessageResponse resendVerification(String rawEmail) {
        if (rawEmail != null && !rawEmail.isBlank()) {
            String email = rawEmail.trim().toLowerCase(Locale.ROOT);
            taiKhoanRepository.findByEmailIgnoreCase(email).ifPresent(account -> {
                if (account.getStatus() == TrangThaiTaiKhoan.UNVERIFIED) {
                    String rawToken = tokenService.generateRawToken();
                    OffsetDateTime now = OffsetDateTime.now();
                    account.setVerifyToken(tokenService.sha256Hex(rawToken));
                    account.setVerifyExpiresAt(now.plusHours(verifyTokenTtlHours));
                    taiKhoanRepository.save(account);
                    try {
                        mailService.sendVerificationEmail(account.getEmail(), rawToken);
                    } catch (RuntimeException exception) {
                        log.error("Không gửi lại được email xác thực cho {}", account.getEmail(), exception);
                    }
                }
            });
        }
        return new MessageResponse("Nếu email tồn tại và chưa xác thực, hệ thống đã gửi lại liên kết xác thực.");
    }

    private AuthException invalidVerifyToken() {
        return new AuthException(
                HttpStatus.BAD_REQUEST,
                "AUTH_INVALID_VERIFY_TOKEN",
                "Liên kết xác thực không hợp lệ."
        );
    }
}
