package com.d4m0n1.clouddrive.common.ratelimit;

import com.d4m0n1.clouddrive.common.web.ApiException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * In-memory sliding-window rate limiter for a single application instance.
 * Counters are lost on restart, which matches docs/spec/limits.md and database.md.
 */
@Service
public class RateLimitService {

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public record Limit(String key, int maxRequests, Duration window) {
    }

    /**
     * Checks every limit without recording, then records a hit in each window if all pass.
     * On denial throws 429 with a Retry-After header (seconds).
     */
    public void consumeOrThrow(Limit... limits) {
        consumeOrThrow(List.of(limits));
    }

    public void consumeOrThrow(List<Limit> limits) {
        long nowMs = System.currentTimeMillis();
        Duration retryAfter = null;

        for (Limit limit : limits) {
            Window window = windows.computeIfAbsent(limit.key(), ignored -> new Window());
            Duration denied = window.retryAfterIfDenied(nowMs, limit.maxRequests(), limit.window());
            if (denied != null && (retryAfter == null || denied.compareTo(retryAfter) > 0)) {
                retryAfter = denied;
            }
        }

        if (retryAfter != null) {
            throw tooManyRequests(retryAfter);
        }

        for (Limit limit : limits) {
            windows.get(limit.key()).record(nowMs, limit.window());
        }
    }

    public static ApiException tooManyRequests(Duration retryAfter) {
        long seconds = Math.max(1, retryAfter.toSeconds());
        ApiException exception = new ApiException(
                HttpStatus.TOO_MANY_REQUESTS,
                "Too many requests. Try again later.");
        exception.getHeaders().set(HttpHeaders.RETRY_AFTER, Long.toString(seconds));
        return exception;
    }

    private static final class Window {

        private final ArrayDeque<Long> timestamps = new ArrayDeque<>();

        private synchronized Duration retryAfterIfDenied(long nowMs, int maxRequests, Duration window) {
            prune(nowMs, window);
            if (timestamps.size() < maxRequests) {
                return null;
            }
            Long oldest = timestamps.peekFirst();
            if (oldest == null) {
                return null;
            }
            return Duration.ofMillis(Math.max(1, oldest + window.toMillis() - nowMs));
        }

        private synchronized void record(long nowMs, Duration window) {
            prune(nowMs, window);
            timestamps.addLast(nowMs);
        }

        private void prune(long nowMs, Duration window) {
            long cutoff = nowMs - window.toMillis();
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                timestamps.removeFirst();
            }
        }
    }
}
