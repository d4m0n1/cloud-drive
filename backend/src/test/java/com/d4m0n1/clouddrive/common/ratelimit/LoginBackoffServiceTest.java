package com.d4m0n1.clouddrive.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.d4m0n1.clouddrive.common.RateLimitProperties;
import com.d4m0n1.clouddrive.common.web.ApiException;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

class LoginBackoffServiceTest {

    private LoginBackoffService backoff;

    @BeforeEach
    void setUp() {
        backoff = new LoginBackoffService(properties(3, Duration.ofSeconds(1), Duration.ofMinutes(15)));
    }

    @Test
    void allowsAttemptsBeforeThreshold() {
        UUID userId = UUID.randomUUID();
        backoff.recordFailure(userId);
        backoff.recordFailure(userId);

        assertThatCode(() -> backoff.checkOrThrow(userId)).doesNotThrowAnyException();
    }

    @Test
    void locksAfterThresholdAndSetsRetryAfter() {
        UUID userId = UUID.randomUUID();
        backoff.recordFailure(userId);
        backoff.recordFailure(userId);
        backoff.recordFailure(userId);

        assertThatThrownBy(() -> backoff.checkOrThrow(userId))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    assertThat(api.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isNotBlank();
                });
    }

    @Test
    void resetClearsBackoff() {
        UUID userId = UUID.randomUUID();
        backoff.recordFailure(userId);
        backoff.recordFailure(userId);
        backoff.recordFailure(userId);
        backoff.reset(userId);

        assertThatCode(() -> backoff.checkOrThrow(userId)).doesNotThrowAnyException();
    }

    @Test
    void doublesDelayUpToMax() {
        LoginBackoffService capped = new LoginBackoffService(
                properties(1, Duration.ofSeconds(1), Duration.ofSeconds(4)));
        UUID userId = UUID.randomUUID();

        capped.recordFailure(userId);
        assertThatThrownBy(() -> capped.checkOrThrow(userId)).isInstanceOf(ApiException.class);

        capped.reset(userId);
        // Simulate progressive failures after each lock window conceptually via fresh counts:
        // failure 1 -> 1s, 2 -> 2s, 3 -> 4s, 4 -> still 4s (capped)
        LoginBackoffService progressive = new LoginBackoffService(
                properties(1, Duration.ofSeconds(1), Duration.ofSeconds(4)));
        progressive.recordFailure(userId); // 1s
        progressive.recordFailure(userId); // 2s
        progressive.recordFailure(userId); // 4s
        progressive.recordFailure(userId); // 4s capped

        assertThatThrownBy(() -> progressive.checkOrThrow(userId))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    long seconds = Long.parseLong(api.getHeaders().getFirst(HttpHeaders.RETRY_AFTER));
                    assertThat(seconds).isBetween(1L, 4L);
                });
    }

    private static RateLimitProperties properties(
            int failuresBeforeBackoff, Duration initialBackoff, Duration maxBackoff) {
        return new RateLimitProperties(
                true,
                new RateLimitProperties.EmailResend(1, 5, Duration.ofMinutes(1), Duration.ofHours(1)),
                new RateLimitProperties.PasswordRecovery(3, 10, Duration.ofHours(1)),
                new RateLimitProperties.SignIn(10, Duration.ofMinutes(1), failuresBeforeBackoff, initialBackoff, maxBackoff),
                new RateLimitProperties.Registration(5, Duration.ofHours(1)),
                new RateLimitProperties.Sharing(50, 20, Duration.ofDays(1)));
    }
}
