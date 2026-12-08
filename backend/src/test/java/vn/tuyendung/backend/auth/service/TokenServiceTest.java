package vn.tuyendung.backend.auth.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TokenServiceTest {

    private final TokenService tokenService = new TokenService();

    @Test
    void generateRawTokenCreatesUrlSafeToken() {
        String token = tokenService.generateRawToken();

        assertThat(token).hasSize(43);
        assertThat(token).matches("[A-Za-z0-9_-]{43}");
        assertThat(tokenService.generateRawToken()).isNotEqualTo(token);
    }

    @Test
    void sha256HexReturnsStableLowercaseHash() {
        String first = tokenService.sha256Hex("raw-token");
        String second = tokenService.sha256Hex("raw-token");

        assertThat(first).hasSize(64);
        assertThat(first).matches("[0-9a-f]{64}");
        assertThat(second).isEqualTo(first);
        assertThat(tokenService.sha256Hex("other-token")).isNotEqualTo(first);
    }
}
