package vn.tuyendung.backend.common.ratelimit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Đăng ký interceptor giới hạn tần suất (429 RATE_LIMITED) cho các đường dẫn nhạy cảm.
 */
@Configuration
@ConditionalOnProperty(name = "app.rate-limit.enabled", havingValue = "true", matchIfMissing = true)
public class RateLimitConfig implements WebMvcConfigurer {

    private final RateLimitInterceptor rateLimitInterceptor;

    public RateLimitConfig(
            @Value("${app.rate-limit.login.max-requests:10}") int loginMaxRequests,
            @Value("${app.rate-limit.login.window-seconds:60}") long loginWindowSeconds,
            @Value("${app.rate-limit.forgot-password.max-requests:5}") int forgotMaxRequests,
            @Value("${app.rate-limit.forgot-password.window-seconds:60}") long forgotWindowSeconds,
            @Value("${app.rate-limit.recommendation.max-requests:20}") int recommendationMaxRequests,
            @Value("${app.rate-limit.recommendation.window-seconds:60}") long recommendationWindowSeconds
    ) {
        SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter();
        this.rateLimitInterceptor = new RateLimitInterceptor(
                limiter,
                loginMaxRequests,
                loginWindowSeconds,
                forgotMaxRequests,
                forgotWindowSeconds,
                recommendationMaxRequests,
                recommendationWindowSeconds
        );
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(rateLimitInterceptor)
                .addPathPatterns(
                        "/api/v1/auth/login",
                        "/api/v1/auth/forgot-password",
                        "/api/v1/candidates/me/recommendations",
                        "/api/v1/candidates/me/recommendations/refresh",
                        "/api/v1/employers/me/jobs/*/suggestions"
                );
    }
}

