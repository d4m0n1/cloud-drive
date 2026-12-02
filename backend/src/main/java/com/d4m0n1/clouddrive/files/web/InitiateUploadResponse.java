package com.d4m0n1.clouddrive.files.web;

import java.net.URI;
import java.time.Instant;
import java.util.UUID;

public record InitiateUploadResponse(UUID uploadId, URI uploadUrl, Instant expiresAt) {
}
