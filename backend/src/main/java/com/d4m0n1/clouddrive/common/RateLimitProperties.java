package com.d4m0n1.clouddrive.common;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "cloud-drive.rate-limits")
public record RateLimitProperties(
        boolean enabled,
        @NotNull EmailResend emailResend,
        @NotNull PasswordRecovery passwordRecovery,
        @NotNull SignIn signIn,
        @NotNull Registration registration,
        @NotNull Sharing sharing) {

    public record EmailResend(
            @Min(1) int perMinute,
            @Min(1) int perHour,
            @NotNull Duration minuteWindow,
            @NotNull Duration hourWindow) {
    }

    public record PasswordRecovery(
            @Min(1) int perEmail,
            @Min(1) int perIp,
            @NotNull Duration window) {
    }

    public record SignIn(
            @Min(1) int perIp,
            @NotNull Duration ipWindow,
            @Min(1) int failuresBeforeBackoff,
            @NotNull Duration initialBackoff,
            @NotNull Duration maxBackoff) {
    }

    public record Registration(
            @Min(1) int perIp,
            @NotNull Duration ipWindow) {
    }

    public record Sharing(
            @Min(1) int linksPerDay,
            @Min(1) int emailGrantsPerDay,
            @NotNull Duration window) {
    }
}
