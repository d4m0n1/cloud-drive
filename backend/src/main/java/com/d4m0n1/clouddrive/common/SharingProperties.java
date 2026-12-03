package com.d4m0n1.clouddrive.common;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "cloud-drive.sharing")
public record SharingProperties(@NotNull Duration emailGrantTtl) {
}
