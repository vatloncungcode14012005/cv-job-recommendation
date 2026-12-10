package vn.tuyendung.backend.common.ratelimit;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bộ đếm trượt theo cửa sổ thời gian (sliding window) an toàn đa luồng trong bộ nhớ.
 */
public class SlidingWindowRateLimiter {

    public record Decision(boolean allowed, long retryAfterSeconds) {
    }

    private final Clock clock;
    private final ConcurrentHashMap<String, ArrayDeque<Long>> buckets = new ConcurrentHashMap<>();

    public SlidingWindowRateLimiter() {
        this(Clock.systemUTC());
    }

    public SlidingWindowRateLimiter(Clock clock) {
        this.clock = clock;
    }

    public Decision tryAcquire(String key, int maxRequests, long windowSeconds) {
        if (maxRequests <= 0 || windowSeconds <= 0) {
            return new Decision(true, 0L);
        }

        long nowMs = clock.millis();
        long windowMs = windowSeconds * 1000L;
        long cutoff = nowMs - windowMs;

        if (buckets.size() > 2048) {
            buckets.entrySet().removeIf(entry -> {
                ArrayDeque<Long> q = entry.getValue();
                synchronized (q) {
                    while (!q.isEmpty() && q.peekFirst() <= cutoff) {
                        q.pollFirst();
                    }
                    return q.isEmpty();
                }
            });
        }

        ArrayDeque<Long> deque = buckets.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (deque) {
            while (!deque.isEmpty() && deque.peekFirst() <= cutoff) {
                deque.pollFirst();
            }
            if (deque.size() >= maxRequests) {
                long oldest = deque.peekFirst();
                long retryAfterSec = Math.max(1L, (long) Math.ceil((oldest + windowMs - nowMs) / 1000.0));
                return new Decision(false, retryAfterSec);
            }
            deque.addLast(nowMs);
            return new Decision(true, 0L);
        }
    }
}

