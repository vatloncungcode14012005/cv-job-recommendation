package vn.tuyendung.backend.common.ratelimit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.tuyendung.backend.auth.config.SecurityConfig;
import vn.tuyendung.backend.auth.controller.AuthController;
import vn.tuyendung.backend.recommendation.controller.RecommendationController;
import vn.tuyendung.backend.common.dto.MessageResponse;
import vn.tuyendung.backend.recommendation.dto.RecommendationResponse;
import vn.tuyendung.backend.auth.dto.TokenResponse;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.auth.service.AuthService;
import vn.tuyendung.backend.recommendation.service.CandidateRecommendationService;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.auth.service.PasswordService;
import vn.tuyendung.backend.auth.service.SessionService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({AuthController.class, RecommendationController.class})
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
@TestPropertySource(properties = {
        "app.rate-limit.enabled=true",
        "app.rate-limit.login.max-requests=2",
        "app.rate-limit.login.window-seconds=60",
        "app.rate-limit.forgot-password.max-requests=2",
        "app.rate-limit.forgot-password.window-seconds=60",
        "app.rate-limit.recommendation.max-requests=2",
        "app.rate-limit.recommendation.window-seconds=60"
})
class RateLimitInterceptorTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private SessionService sessionService;

    @MockitoBean
    private PasswordService passwordService;

    @MockitoBean
    private CandidateRecommendationService candidateRecommendationService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void slidingWindowAllowsAfterWindowExpiresAndIsolatesKeys() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-10T10:00:00Z"));
        SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(clock);

        assertThat(limiter.tryAcquire("ip:1.1.1.1", 2, 60).allowed()).isTrue();
        clock.advanceSeconds(10);
        assertThat(limiter.tryAcquire("ip:1.1.1.1", 2, 60).allowed()).isTrue();

        SlidingWindowRateLimiter.Decision blocked = limiter.tryAcquire("ip:1.1.1.1", 2, 60);
        assertThat(blocked.allowed()).isFalse();
        assertThat(blocked.retryAfterSeconds()).isBetween(1L, 60L);

        // Key khác không bị ảnh hưởng
        assertThat(limiter.tryAcquire("ip:2.2.2.2", 2, 60).allowed()).isTrue();

        // Sau khi cửa sổ 60s trôi qua khỏi lần gọi đầu tiên thì cho phép lại
        clock.advanceSeconds(51);
        assertThat(limiter.tryAcquire("ip:1.1.1.1", 2, 60).allowed()).isTrue();
    }

    @Test
    void loginReturns429RateLimitedAfterThresholdPerIp() throws Exception {
        when(sessionService.login(any())).thenReturn(new TokenResponse(
                1L, "u@example.com", VaiTroTaiKhoan.CANDIDATE, TrangThaiTaiKhoan.ACTIVE,
                "Bearer", "access", 3600, "refresh", 2592000
        ));

        String body = """
                {
                  "email": "u@example.com",
                  "password": "Password123"
                }
                """;

        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .header("X-Forwarded-For", "198.51.100.10")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Forwarded-For", "198.51.100.10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.error.code").value("RATE_LIMITED"))
                .andExpect(jsonPath("$.error.message").value("Vui lòng thử lại sau ít phút."))
                .andExpect(jsonPath("$.traceId").isNotEmpty());

        // IP khác vẫn gọi bình thường
        mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Forwarded-For", "198.51.100.11")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
    }

    @Test
    void forgotPasswordReturns429RateLimitedAfterThreshold() throws Exception {
        when(passwordService.forgotPassword(any())).thenReturn(new MessageResponse("OK"));
        String body = "{\"email\":\"user@example.com\"}";

        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post("/api/v1/auth/forgot-password")
                            .header("X-Forwarded-For", "198.51.100.20")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .header("X-Forwarded-For", "198.51.100.20")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.error.code").value("RATE_LIMITED"));
    }

    @Test
    void recommendationReturns429RateLimitedPerAuthenticatedAccount() throws Exception {
        mockCandidateAuth("token-101", 101L, "cand101@example.com");
        mockCandidateAuth("token-102", 102L, "cand102@example.com");
        when(candidateRecommendationService.getRecommendations(any(), anyInt(), anyBoolean()))
                .thenReturn(new RecommendationResponse(null, null, List.of(), null, List.of()));

        for (int i = 0; i < 2; i++) {
            mockMvc.perform(get("/api/v1/candidates/me/recommendations")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer token-101"))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/v1/candidates/me/recommendations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-101"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.error.code").value("RATE_LIMITED"));

        // Tài khoản khác không bị giới hạn chung
        mockMvc.perform(get("/api/v1/candidates/me/recommendations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-102"))
                .andExpect(status().isOk());
    }

    private void mockCandidateAuth(String rawToken, Long accountId, String email) {
        Jwt jwt = Jwt.withTokenValue(rawToken)
                .header("alg", "HS256")
                .subject(String.valueOf(accountId))
                .build();
        when(jwtService.parseAccessToken(eq(rawToken))).thenReturn(jwt);

        TaiKhoan account = new TaiKhoan();
        account.setAccountId(accountId);
        account.setEmail(email);
        account.setRole(VaiTroTaiKhoan.CANDIDATE);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        when(taiKhoanRepository.findById(accountId)).thenReturn(Optional.of(account));
    }

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> current;

        private MutableClock(Instant initial) {
            this.current = new AtomicReference<>(initial);
        }

        void advanceSeconds(long seconds) {
            current.updateAndGet(now -> now.plusSeconds(seconds));
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current.get();
        }
    }
}

