package vn.tuyendung.backend.auth.service;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "test-secret-phai-dai-it-nhat-32-ky-tu-cho-hs256";
    private static final String ISSUER = "https://test-issuer.local";

    @Test
    void createsAndParsesAccessToken() {
        JwtService jwtService = new JwtService(SECRET, ISSUER, 60);
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(10L);
        account.setEmail("candidate@example.com");
        account.setRole(VaiTroTaiKhoan.CANDIDATE);

        String token = jwtService.createAccessToken(account);
        Jwt jwt = jwtService.parseAccessToken(token);

        assertThat(jwt.getSubject()).isEqualTo("10");
        assertThat(jwt.getClaimAsString("email")).isEqualTo("candidate@example.com");
        assertThat(jwt.getClaimAsString("role")).isEqualTo("CANDIDATE");
        assertThat(jwt.getIssuer().toString()).isEqualTo(ISSUER);
        assertThat(jwt.getExpiresAt()).isAfter(jwt.getIssuedAt());
        assertThat(jwtService.accessTokenTtlSeconds()).isEqualTo(3600);
    }

    @Test
    void rejectsShortSecret() {
        assertThatThrownBy(() -> new JwtService("short", ISSUER, 60))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }
}
