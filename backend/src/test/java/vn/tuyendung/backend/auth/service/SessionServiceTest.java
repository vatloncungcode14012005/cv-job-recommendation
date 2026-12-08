package vn.tuyendung.backend.auth.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.tuyendung.backend.auth.dto.LoginRequest;
import vn.tuyendung.backend.auth.dto.RefreshTokenRequest;
import vn.tuyendung.backend.auth.dto.TokenResponse;
import vn.tuyendung.backend.auth.entity.RefreshToken;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.RefreshTokenRepository;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SessionServiceTest {

    @Mock
    private TaiKhoanRepository taiKhoanRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private TokenService tokenService;

    private SessionService sessionService;

    @BeforeEach
    void setUp() {
        sessionService = new SessionService(
                taiKhoanRepository,
                refreshTokenRepository,
                passwordEncoder,
                jwtService,
                tokenService,
                30
        );
    }

    @Test
    void loginReturnsTokensForActiveAccount() {
        TaiKhoan account = account(TrangThaiTaiKhoan.ACTIVE);
        when(taiKhoanRepository.findByEmailIgnoreCase("candidate@example.com"))
                .thenReturn(Optional.of(account));
        when(passwordEncoder.matches("MatKhau123", "bcrypt-hash")).thenReturn(true);
        when(tokenService.generateRawToken()).thenReturn("refresh-token");
        when(tokenService.sha256Hex("refresh-token")).thenReturn("refresh-hash");
        when(jwtService.createAccessToken(account)).thenReturn("access-token");
        when(jwtService.accessTokenTtlSeconds()).thenReturn(3600L);
        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TokenResponse response = sessionService.login(
                new LoginRequest(" Candidate@Example.com ", "MatKhau123")
        );

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.refreshToken()).isEqualTo("refresh-token");
        assertThat(response.accessTokenExpiresInSeconds()).isEqualTo(3600);
        assertThat(response.refreshTokenExpiresInSeconds()).isEqualTo(2592000);
        assertThat(account.getLastLoginAt()).isNotNull();
        verify(taiKhoanRepository).save(account);

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(captor.capture());
        RefreshToken saved = captor.getValue();
        assertThat(saved.getAccountId()).isEqualTo(10L);
        assertThat(saved.getTokenHash()).isEqualTo("refresh-hash");
        assertThat(saved.getExpiresAt()).isAfter(OffsetDateTime.now().plusDays(29));
    }

    @Test
    void loginRejectsUnknownEmail() {
        when(taiKhoanRepository.findByEmailIgnoreCase("candidate@example.com"))
                .thenReturn(Optional.empty());

        AuthException exception = catchThrowableOfType(
                () -> sessionService.login(new LoginRequest("candidate@example.com", "MatKhau123")),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_INVALID_CREDENTIALS");
        verifyNoInteractions(refreshTokenRepository, jwtService, tokenService);
    }

    @Test
    void loginRejectsWrongPassword() {
        TaiKhoan account = account(TrangThaiTaiKhoan.ACTIVE);
        when(taiKhoanRepository.findByEmailIgnoreCase("candidate@example.com"))
                .thenReturn(Optional.of(account));
        when(passwordEncoder.matches("sai-mat-khau", "bcrypt-hash")).thenReturn(false);

        AuthException exception = catchThrowableOfType(
                () -> sessionService.login(new LoginRequest("candidate@example.com", "sai-mat-khau")),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_INVALID_CREDENTIALS");
        verify(taiKhoanRepository, never()).save(any(TaiKhoan.class));
        verifyNoInteractions(refreshTokenRepository, jwtService, tokenService);
    }

    @Test
    void loginRejectsUnverifiedAccount() {
        TaiKhoan account = account(TrangThaiTaiKhoan.UNVERIFIED);
        when(taiKhoanRepository.findByEmailIgnoreCase("candidate@example.com"))
                .thenReturn(Optional.of(account));
        when(passwordEncoder.matches("MatKhau123", "bcrypt-hash")).thenReturn(true);

        AuthException exception = catchThrowableOfType(
                () -> sessionService.login(new LoginRequest("candidate@example.com", "MatKhau123")),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_EMAIL_NOT_VERIFIED");
        verify(taiKhoanRepository, never()).save(any(TaiKhoan.class));
        verifyNoInteractions(refreshTokenRepository, jwtService, tokenService);
    }

    @Test
    void loginRejectsLockedAccount() {
        TaiKhoan account = account(TrangThaiTaiKhoan.LOCKED);
        when(taiKhoanRepository.findByEmailIgnoreCase("candidate@example.com"))
                .thenReturn(Optional.of(account));
        when(passwordEncoder.matches("MatKhau123", "bcrypt-hash")).thenReturn(true);

        AuthException exception = catchThrowableOfType(
                () -> sessionService.login(new LoginRequest("candidate@example.com", "MatKhau123")),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_ACCOUNT_LOCKED");
        verify(taiKhoanRepository, never()).save(any(TaiKhoan.class));
        verifyNoInteractions(refreshTokenRepository, jwtService, tokenService);
    }

    @Test
    void refreshRotatesValidToken() {
        TaiKhoan account = account(TrangThaiTaiKhoan.ACTIVE);
        RefreshToken oldToken = refreshToken("old-hash", OffsetDateTime.now().plusDays(10));
        when(tokenService.sha256Hex("old-refresh")).thenReturn("old-hash");
        when(refreshTokenRepository.findByTokenHashForUpdate("old-hash"))
                .thenReturn(Optional.of(oldToken));
        when(taiKhoanRepository.findById(10L)).thenReturn(Optional.of(account));
        when(tokenService.generateRawToken()).thenReturn("new-refresh");
        when(tokenService.sha256Hex("new-refresh")).thenReturn("new-hash");
        when(jwtService.createAccessToken(account)).thenReturn("access-token");
        when(jwtService.accessTokenTtlSeconds()).thenReturn(3600L);
        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TokenResponse response = sessionService.refresh(new RefreshTokenRequest("old-refresh"));

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.refreshToken()).isEqualTo("new-refresh");
        assertThat(oldToken.getRevokedAt()).isNotNull();
        assertThat(oldToken.getReplacedByTokenHash()).isEqualTo("new-hash");

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository, org.mockito.Mockito.times(2)).save(captor.capture());
        List<RefreshToken> saved = captor.getAllValues();
        assertThat(saved)
                .anySatisfy(token -> {
                    assertThat(token.getAccountId()).isEqualTo(10L);
                    assertThat(token.getTokenHash()).isEqualTo("new-hash");
                });
    }

    @Test
    void refreshRejectsUnknownToken() {
        when(tokenService.sha256Hex("unknown")).thenReturn("unknown-hash");
        when(refreshTokenRepository.findByTokenHashForUpdate("unknown-hash"))
                .thenReturn(Optional.empty());

        AuthException exception = catchThrowableOfType(
                () -> sessionService.refresh(new RefreshTokenRequest("unknown")),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_INVALID_REFRESH_TOKEN");
        verifyNoInteractions(taiKhoanRepository, jwtService);
    }

    @Test
    void refreshRejectsExpiredToken() {
        RefreshToken oldToken = refreshToken("old-hash", OffsetDateTime.now().minusMinutes(1));
        when(tokenService.sha256Hex("old-refresh")).thenReturn("old-hash");
        when(refreshTokenRepository.findByTokenHashForUpdate("old-hash"))
                .thenReturn(Optional.of(oldToken));
        when(refreshTokenRepository.save(oldToken)).thenReturn(oldToken);

        AuthException exception = catchThrowableOfType(
                () -> sessionService.refresh(new RefreshTokenRequest("old-refresh")),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_REFRESH_TOKEN_EXPIRED");
        assertThat(oldToken.getRevokedAt()).isNotNull();
        verify(refreshTokenRepository).save(oldToken);
        verifyNoInteractions(taiKhoanRepository, jwtService);
    }

    @Test
    void refreshRejectsReusedRotatedTokenAndRevokesAllSessions() {
        RefreshToken oldToken = refreshToken("old-hash", OffsetDateTime.now().plusDays(10));
        oldToken.setRevokedAt(OffsetDateTime.now().minusMinutes(5));
        oldToken.setReplacedByTokenHash("new-hash");
        when(tokenService.sha256Hex("old-refresh")).thenReturn("old-hash");
        when(refreshTokenRepository.findByTokenHashForUpdate("old-hash"))
                .thenReturn(Optional.of(oldToken));

        AuthException exception = catchThrowableOfType(
                () -> sessionService.refresh(new RefreshTokenRequest("old-refresh")),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_REFRESH_TOKEN_REUSED");
        verify(refreshTokenRepository).revokeAllActiveByAccountId(
                org.mockito.ArgumentMatchers.eq(10L),
                any(OffsetDateTime.class)
        );
        verifyNoInteractions(taiKhoanRepository, jwtService);
    }

    @Test
    void refreshRejectsLoggedOutTokenWithoutRevokingOthers() {
        RefreshToken oldToken = refreshToken("old-hash", OffsetDateTime.now().plusDays(10));
        oldToken.setRevokedAt(OffsetDateTime.now().minusMinutes(5));
        when(tokenService.sha256Hex("old-refresh")).thenReturn("old-hash");
        when(refreshTokenRepository.findByTokenHashForUpdate("old-hash"))
                .thenReturn(Optional.of(oldToken));

        AuthException exception = catchThrowableOfType(
                () -> sessionService.refresh(new RefreshTokenRequest("old-refresh")),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_INVALID_REFRESH_TOKEN");
        verify(refreshTokenRepository, never()).revokeAllActiveByAccountId(any(), any());
        verifyNoInteractions(taiKhoanRepository, jwtService);
    }

    @Test
    void refreshRejectsLockedAccount() {
        TaiKhoan account = account(TrangThaiTaiKhoan.LOCKED);
        RefreshToken oldToken = refreshToken("old-hash", OffsetDateTime.now().plusDays(10));
        when(tokenService.sha256Hex("old-refresh")).thenReturn("old-hash");
        when(refreshTokenRepository.findByTokenHashForUpdate("old-hash"))
                .thenReturn(Optional.of(oldToken));
        when(taiKhoanRepository.findById(10L)).thenReturn(Optional.of(account));

        AuthException exception = catchThrowableOfType(
                () -> sessionService.refresh(new RefreshTokenRequest("old-refresh")),
                AuthException.class
        );

        assertThat(exception.getCode()).isEqualTo("AUTH_ACCOUNT_LOCKED");
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
        verifyNoInteractions(jwtService);
    }

    @Test
    void logoutRevokesToken() {
        RefreshToken token = refreshToken("refresh-hash", OffsetDateTime.now().plusDays(10));
        when(tokenService.sha256Hex("refresh-token")).thenReturn("refresh-hash");
        when(refreshTokenRepository.findByTokenHash("refresh-hash")).thenReturn(Optional.of(token));
        when(refreshTokenRepository.save(token)).thenReturn(token);

        var response = sessionService.logout("refresh-token");

        assertThat(response.message()).isEqualTo("Đăng xuất thành công.");
        assertThat(token.getRevokedAt()).isNotNull();
        verify(refreshTokenRepository).save(token);
    }

    @Test
    void logoutIsIdempotentForUnknownToken() {
        when(tokenService.sha256Hex("refresh-token")).thenReturn("refresh-hash");
        when(refreshTokenRepository.findByTokenHash("refresh-hash")).thenReturn(Optional.empty());

        var response = sessionService.logout("refresh-token");

        assertThat(response.message()).isEqualTo("Đăng xuất thành công.");
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test
    void currentUserReturnsAccountStatus() {
        TaiKhoan account = account(TrangThaiTaiKhoan.ACTIVE);
        when(taiKhoanRepository.findById(10L)).thenReturn(Optional.of(account));

        var response = sessionService.currentUser(
                new AuthenticatedUser(10L, "candidate@example.com", VaiTroTaiKhoan.CANDIDATE)
        );

        assertThat(response.accountId()).isEqualTo(10L);
        assertThat(response.email()).isEqualTo("candidate@example.com");
        assertThat(response.status()).isEqualTo(TrangThaiTaiKhoan.ACTIVE);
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

    private RefreshToken refreshToken(String hash, OffsetDateTime expiresAt) {
        RefreshToken token = new RefreshToken();
        token.setAccountId(10L);
        token.setTokenHash(hash);
        token.setExpiresAt(expiresAt);
        return token;
    }
}
