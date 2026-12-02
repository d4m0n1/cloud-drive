package com.d4m0n1.clouddrive.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.d4m0n1.clouddrive.common.web.ApiException;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

class RateLimitServiceTest {

    private final RateLimitService rateLimits = new RateLimitService();

    @Test
    void allowsRequestsUnderLimit() {
        RateLimitService.Limit limit = new RateLimitService.Limit("test", 2, Duration.ofMinutes(1));

        assertThatCode(() -> rateLimits.consumeOrThrow(limit)).doesNotThrowAnyException();
        assertThatCode(() -> rateLimits.consumeOrThrow(limit)).doesNotThrowAnyException();
    }

    @Test
    void rejectsWhenLimitExceededAndSetsRetryAfter() {
        RateLimitService.Limit limit = new RateLimitService.Limit("test-reject", 1, Duration.ofMinutes(1));
        rateLimits.consumeOrThrow(limit);

        assertThatThrownBy(() -> rateLimits.consumeOrThrow(limit))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    assertThat(api.getBody().getDetail()).isEqualTo("Too many requests. Try again later.");
                    assertThat(api.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isNotBlank();
                    assertThat(Long.parseLong(api.getHeaders().getFirst(HttpHeaders.RETRY_AFTER))).isPositive();
                });
    }

    @Test
    void doesNotRecordHitsWhenAnyLimitFails() {
        RateLimitService.Limit soft = new RateLimitService.Limit("combo:soft", 2, Duration.ofMinutes(1));
        RateLimitService.Limit hard = new RateLimitService.Limit("combo:hard", 1, Duration.ofMinutes(1));

        rateLimits.consumeOrThrow(soft, hard);

        assertThatThrownBy(() -> rateLimits.consumeOrThrow(soft, hard))
                .isInstanceOf(ApiException.class);

        // soft still has room because the failed attempt did not record.
        assertThatCode(() -> rateLimits.consumeOrThrow(soft)).doesNotThrowAnyException();
    }
}
