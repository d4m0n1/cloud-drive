package com.d4m0n1.clouddrive.auth.web;

import java.time.Instant;
import java.util.UUID;

public record SessionResponse(
        UUID id,
        String ip,
        String userAgent,
        Instant createdAt,
        Instant lastSeenAt,
        boolean current) {
}
