package vn.tuyendung.backend.common.ratelimit;

/**
 * Ngoại lệ ném ra khi client vượt quá giới hạn tần suất gọi API (HTTP 429 RATE_LIMITED).
 */
public class RateLimitExceededException extends RuntimeException {

    private final long retryAfterSeconds;

    public RateLimitExceededException(long retryAfterSeconds) {
        super("Vui lòng thử lại sau ít phút.");
        this.retryAfterSeconds = Math.max(1L, retryAfterSeconds);
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}

