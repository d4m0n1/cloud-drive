package com.d4m0n1.clouddrive.common;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "cloud-drive.files")
public record FilesProperties(
        @Min(1) int maxNestingDepth,
        @Min(1) int maxObjectsPerFolder,
        @Min(1) int nameMinLength,
        @Min(1) int nameMaxLength) {
}
