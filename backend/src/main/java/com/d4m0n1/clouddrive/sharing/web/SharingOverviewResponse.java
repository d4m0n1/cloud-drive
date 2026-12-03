package com.d4m0n1.clouddrive.sharing.web;

import com.d4m0n1.clouddrive.files.domain.NodeType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SharingOverviewResponse(List<LinkItem> links, List<GrantItem> grants) {

    public record LinkItem(
            UUID nodeId,
            String nodeName,
            NodeType nodeType,
            String token,
            String url,
            Instant createdAt) {
    }

    public record GrantItem(
            UUID id,
            UUID nodeId,
            String nodeName,
            NodeType nodeType,
            String granteeNickname,
            String granteeEmail,
            Instant createdAt,
            Instant expiresAt) {
    }
}
