package vn.tuyendung.backend.common.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;

import java.util.regex.Pattern;

/**
 * Interceptor giới hạn tần suất cho đăng nhập, quên mật khẩu và các endpoint gợi ý AI (HTTP 429).
 */
public class RateLimitInterceptor implements HandlerInterceptor {

    private static final Pattern EMPLOYER_SUGGESTIONS_PATH =
            Pattern.compile("^/api/v1/employers/me/jobs/[^/]+/suggestions$");

    private final SlidingWindowRateLimiter limiter;
    private final int loginMaxRequests;
    private final long loginWindowSeconds;
    private final int forgotMaxRequests;
    private final long forgotWindowSeconds;
    private final int recommendationMaxRequests;
    private final long recommendationWindowSeconds;

    public RateLimitInterceptor(
            SlidingWindowRateLimiter limiter,
            int loginMaxRequests,
            long loginWindowSeconds,
            int forgotMaxRequests,
            long forgotWindowSeconds,
            int recommendationMaxRequests,
            long recommendationWindowSeconds
    ) {
        this.limiter = limiter;
        this.loginMaxRequests = loginMaxRequests;
        this.loginWindowSeconds = loginWindowSeconds;
        this.forgotMaxRequests = forgotMaxRequests;
        this.forgotWindowSeconds = forgotWindowSeconds;
        this.recommendationMaxRequests = recommendationMaxRequests;
        this.recommendationWindowSeconds = recommendationWindowSeconds;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String path = resolveNormalizedPath(request);
        String method = request.getMethod();

        SlidingWindowRateLimiter.Decision decision = null;
        if (HttpMethod.POST.matches(method) && "/api/v1/auth/login".equals(path)) {
            decision = limiter.tryAcquire(
                    "login:" + resolveClientIp(request),
                    loginMaxRequests,
                    loginWindowSeconds
            );
        } else if (HttpMethod.POST.matches(method) && "/api/v1/auth/forgot-password".equals(path)) {
            decision = limiter.tryAcquire(
                    "forgot-password:" + resolveClientIp(request),
                    forgotMaxRequests,
                    forgotWindowSeconds
            );
        } else if (isRecommendationCall(method, path)) {
            decision = limiter.tryAcquire(
                    "recommendation:" + resolveActorKey(request),
                    recommendationMaxRequests,
                    recommendationWindowSeconds
            );
        }

        if (decision != null && !decision.allowed()) {
            throw new RateLimitExceededException(decision.retryAfterSeconds());
        }
        return true;
    }

    private static boolean isRecommendationCall(String method, String path) {
        if (HttpMethod.GET.matches(method) && "/api/v1/candidates/me/recommendations".equals(path)) {
            return true;
        }
        if (HttpMethod.POST.matches(method) && "/api/v1/candidates/me/recommendations/refresh".equals(path)) {
            return true;
        }
        return HttpMethod.GET.matches(method) && EMPLOYER_SUGGESTIONS_PATH.matcher(path).matches();
    }

    private static String resolveNormalizedPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }

    private static String resolveActorKey(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return "acct:" + user.accountId();
        }
        return "ip:" + resolveClientIp(request);
    }

    private static String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String first = forwarded.split(",")[0].trim();
            if (!first.isEmpty()) {
                return first;
            }
        }
        String remoteAddr = request.getRemoteAddr();
        return (remoteAddr == null || remoteAddr.isBlank()) ? "unknown" : remoteAddr;
    }
}

