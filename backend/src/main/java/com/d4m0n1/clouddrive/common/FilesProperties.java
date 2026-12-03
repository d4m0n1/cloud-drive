package com.d4m0n1.clouddrive.common;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "cloud-drive.files")
public record FilesProperties(
        @Min(1) int maxNestingDepth,
        @Min(1) int maxObjectsPerFolder,
        @Min(1) int nameMinLength,
        @Min(1) int nameMaxLength,
        @Min(1) long maxFileSizeBytes,
        @Min(1) int maxConcurrentUploads,
        @NotNull Duration incompleteUploadRetention,
        @NotNull Duration trashRetention,
        @Min(1) long serviceStorageLimitBytes,
        @Min(1) long previewTextMaxBytes,
        @Min(1) long previewImageMaxBytes,
        @Min(1) long previewPdfMaxBytes) {
}
