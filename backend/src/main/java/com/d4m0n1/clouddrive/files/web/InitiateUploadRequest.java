package com.d4m0n1.clouddrive.files.web;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record InitiateUploadRequest(
        @NotNull UUID parentId,
        @NotBlank String name,
        @Min(0) long sizeBytes,
        @NotBlank String contentType) {
}
