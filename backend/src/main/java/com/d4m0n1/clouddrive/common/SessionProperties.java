package com.d4m0n1.clouddrive.common;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "cloud-drive.session")
public record SessionProperties(
        @NotBlank String cookieName,
        boolean cookieSecure,
        @NotNull Duration idleLifetime,
        @NotNull Duration absoluteLifetime,
        @NotNull Duration lastSeenThrottle,
        @Min(1) int userAgentMaxLength) {
}
