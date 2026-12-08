package vn.tuyendung.backend.auth.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tuyendung.backend.auth.dto.CurrentUserResponse;
import vn.tuyendung.backend.auth.dto.LoginRequest;
import vn.tuyendung.backend.auth.dto.LogoutResponse;
import vn.tuyendung.backend.auth.dto.RefreshTokenRequest;
import vn.tuyendung.backend.auth.dto.TokenResponse;
import vn.tuyendung.backend.auth.entity.RefreshToken;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.RefreshTokenRepository;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Locale;

@Service
public class SessionService {

    private final TaiKhoanRepository taiKhoanRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TokenService tokenService;
    private final long refreshTokenTtlDays;

    public SessionService(
            TaiKhoanRepository taiKhoanRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            TokenService tokenService,
            @Value("${app.jwt.refresh-token-ttl-days}") long refreshTokenTtlDays
    ) {
        this.taiKhoanRepository = taiKhoanRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.tokenService = tokenService;
        this.refreshTokenTtlDays = refreshTokenTtlDays;
    }

    @Transactional
    public TokenResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        TaiKhoan account = taiKhoanRepository.findByEmailIgnoreCase(email)
                .orElseThrow(this::invalidCredentials);

        if (!passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            throw invalidCredentials();
        }

        ensureActive(account);
        account.setLastLoginAt(OffsetDateTime.now());
        taiKhoanRepository.save(account);

        return issueTokens(account);
    }

    @Transactional(noRollbackFor = AuthException.class)
    public TokenResponse refresh(RefreshTokenRequest request) {
        String oldTokenHash = tokenService.sha256Hex(request.refreshToken());
        RefreshToken oldToken = refreshTokenRepository.findByTokenHashForUpdate(oldTokenHash)
                .orElseThrow(this::invalidRefreshToken);

        OffsetDateTime now = OffsetDateTime.now();
        if (oldToken.getRevokedAt() != null) {
            if (oldToken.getReplacedByTokenHash() != null) {
                refreshTokenRepository.revokeAllActiveByAccountId(oldToken.getAccountId(), now);
                throw new AuthException(
                        HttpStatus.UNAUTHORIZED,
                        "AUTH_REFRESH_TOKEN_REUSED",
                        "Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại."
                );
            }
            throw invalidRefreshToken();
        }

        if (!oldToken.getExpiresAt().isAfter(now)) {
            oldToken.setRevokedAt(now);
            refreshTokenRepository.save(oldToken);
            throw new AuthException(
                    HttpStatus.UNAUTHORIZED,
                    "AUTH_REFRESH_TOKEN_EXPIRED",
                    "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại."
            );
        }

        TaiKhoan account = taiKhoanRepository.findById(oldToken.getAccountId())
                .orElseThrow(this::invalidRefreshToken);
        ensureActive(account);

        String rawNewToken = tokenService.generateRawToken();
        String newTokenHash = tokenService.sha256Hex(rawNewToken);

        oldToken.setRevokedAt(now);
        oldToken.setReplacedByTokenHash(newTokenHash);
        refreshTokenRepository.save(oldToken);

        RefreshToken newToken = new RefreshToken();
        newToken.setAccountId(account.getAccountId());
        newToken.setTokenHash(newTokenHash);
        newToken.setExpiresAt(now.plusDays(refreshTokenTtlDays));
        refreshTokenRepository.save(newToken);

        return tokenResponse(account, rawNewToken);
    }

    @Transactional
    public LogoutResponse logout(String rawRefreshToken) {
        String tokenHash = tokenService.sha256Hex(rawRefreshToken);
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
            if (token.getRevokedAt() == null) {
                token.setRevokedAt(OffsetDateTime.now());
                refreshTokenRepository.save(token);
            }
        });
        return new LogoutResponse("Đăng xuất thành công.");
    }

    @Transactional(readOnly = true)
    public CurrentUserResponse currentUser(AuthenticatedUser principal) {
        TaiKhoan account = taiKhoanRepository.findById(principal.accountId())
                .orElseThrow(() -> new AuthException(
                        HttpStatus.UNAUTHORIZED,
                        "AUTH_UNAUTHORIZED",
                        "Phiên đăng nhập không hợp lệ."
                ));
        return new CurrentUserResponse(
                account.getAccountId(),
                account.getEmail(),
                account.getRole(),
                account.getStatus()
        );
    }

    private TokenResponse issueTokens(TaiKhoan account) {
        String rawRefreshToken = tokenService.generateRawToken();
        String refreshTokenHash = tokenService.sha256Hex(rawRefreshToken);

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setAccountId(account.getAccountId());
        refreshToken.setTokenHash(refreshTokenHash);
        refreshToken.setExpiresAt(OffsetDateTime.now().plusDays(refreshTokenTtlDays));
        refreshTokenRepository.save(refreshToken);

        return tokenResponse(account, rawRefreshToken);
    }

    private TokenResponse tokenResponse(TaiKhoan account, String rawRefreshToken) {
        return new TokenResponse(
                account.getAccountId(),
                account.getEmail(),
                account.getRole(),
                account.getStatus(),
                "Bearer",
                jwtService.createAccessToken(account),
                jwtService.accessTokenTtlSeconds(),
                rawRefreshToken,
                Duration.ofDays(refreshTokenTtlDays).toSeconds()
        );
    }

    private void ensureActive(TaiKhoan account) {
        if (account.getStatus() == TrangThaiTaiKhoan.UNVERIFIED) {
            throw new AuthException(
                    HttpStatus.FORBIDDEN,
                    "AUTH_EMAIL_NOT_VERIFIED",
                    "Vui lòng xác thực email trước khi đăng nhập."
            );
        }
        if (account.getStatus() == TrangThaiTaiKhoan.LOCKED) {
            throw new AuthException(
                    HttpStatus.FORBIDDEN,
                    "AUTH_ACCOUNT_LOCKED",
                    "Tài khoản đã bị khóa. Vui lòng liên hệ quản trị viên."
            );
        }
    }

    private AuthException invalidCredentials() {
        return new AuthException(
                HttpStatus.UNAUTHORIZED,
                "AUTH_INVALID_CREDENTIALS",
                "Email hoặc mật khẩu không đúng."
        );
    }

    private AuthException invalidRefreshToken() {
        return new AuthException(
                HttpStatus.UNAUTHORIZED,
                "AUTH_INVALID_REFRESH_TOKEN",
                "Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại."
        );
    }
}
