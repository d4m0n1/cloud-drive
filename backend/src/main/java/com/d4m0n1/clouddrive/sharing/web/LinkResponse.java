package com.d4m0n1.clouddrive.sharing.web;

import java.time.Instant;
import java.util.UUID;

public record LinkResponse(UUID nodeId, String token, String url, Instant createdAt) {
}
