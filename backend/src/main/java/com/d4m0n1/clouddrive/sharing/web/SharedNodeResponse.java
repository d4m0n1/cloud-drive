package com.d4m0n1.clouddrive.sharing.web;

import com.d4m0n1.clouddrive.files.domain.NodeType;
import java.time.Instant;
import java.util.UUID;

public record SharedNodeResponse(
        UUID id,
        NodeType type,
        String name,
        Long sizeBytes,
        String contentType,
        String ownerNickname,
        Instant grantedAt,
        Instant createdAt,
        Instant updatedAt) {
}
