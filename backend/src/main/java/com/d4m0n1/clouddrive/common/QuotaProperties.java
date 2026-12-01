package com.d4m0n1.clouddrive.common;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "cloud-drive.quota")
public record QuotaProperties(@Min(0) long freeBytes) {
}
