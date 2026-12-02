package com.d4m0n1.clouddrive.common.ratelimit;

import com.d4m0n1.clouddrive.common.RateLimitProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * In-memory failed sign-in backoff per account.
 * After {@code failuresBeforeBackoff} failures, further attempts wait with a doubling delay
 * capped at {@code maxBackoff}.
 */
@Service
public class LoginBackoffService {

    private final ConcurrentHashMap<UUID, State> states = new ConcurrentHashMap<>();
    private final RateLimitProperties.SignIn settings;

    public LoginBackoffService(RateLimitProperties properties) {
        this.settings = properties.signIn();
    }

    public void checkOrThrow(UUID userId) {
        State state = states.get(userId);
        if (state == null) {
            return;
        }
        Instant now = Instant.now();
        Instant lockedUntil = state.lockedUntil;
        if (lockedUntil != null && now.isBefore(lockedUntil)) {
            throw RateLimitService.tooManyRequests(Duration.between(now, lockedUntil));
        }
    }

    public void recordFailure(UUID userId) {
        states.compute(userId, (id, existing) -> {
            State state = existing == null ? new State() : existing;
            state.failureCount++;
            if (state.failureCount >= settings.failuresBeforeBackoff()) {
                int excess = state.failureCount - settings.failuresBeforeBackoff();
                Duration delay = settings.initialBackoff().multipliedBy(1L << Math.min(excess, 30));
                if (delay.compareTo(settings.maxBackoff()) > 0) {
                    delay = settings.maxBackoff();
                }
                state.lockedUntil = Instant.now().plus(delay);
            }
            return state;
        });
    }

    public void reset(UUID userId) {
        states.remove(userId);
    }

    private static final class State {
        private int failureCount;
        private Instant lockedUntil;
    }
}
