package com.d4m0n1.clouddrive.common.storage;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "cloud-drive.storage")
public record StorageProperties(
        boolean enabled,
        @NotBlank String endpoint,
        String publicEndpoint,
        @NotBlank String region,
        @NotBlank String bucket,
        @NotBlank String accessKey,
        @NotBlank String secretKey,
        boolean pathStyleAccess,
        boolean createBucket,
        @NotNull Duration uploadUrlTtl,
        @NotNull Duration downloadUrlTtl) {

    /**
     * Address embedded in presigned URLs. The browser opens these, so this can
     * differ from {@code endpoint} when the API reaches storage on an internal host.
     */
    public String presignEndpoint() {
        if (publicEndpoint == null || publicEndpoint.isBlank()) {
            return endpoint;
        }
        return publicEndpoint;
    }
}
