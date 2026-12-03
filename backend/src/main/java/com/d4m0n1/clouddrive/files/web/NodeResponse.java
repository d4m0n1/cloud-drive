package com.d4m0n1.clouddrive.files.web;

import com.d4m0n1.clouddrive.files.domain.Node;
import com.d4m0n1.clouddrive.files.domain.NodeType;
import java.time.Instant;
import java.util.UUID;

public record NodeResponse(
        UUID id,
        UUID parentId,
        NodeType type,
        String name,
        Long sizeBytes,
        String contentType,
        Instant createdAt,
        Instant updatedAt,
        boolean shared) {

    public static NodeResponse from(Node node) {
        return new NodeResponse(
                node.getId(),
                node.getParentId(),
                node.getType(),
                node.getName(),
                node.getSizeBytes(),
                node.getContentType(),
                node.getCreatedAt(),
                node.getUpdatedAt(),
                false);
    }

    public NodeResponse withShared(boolean shared) {
        return new NodeResponse(
                id, parentId, type, name, sizeBytes, contentType, createdAt, updatedAt, shared);
    }
}
