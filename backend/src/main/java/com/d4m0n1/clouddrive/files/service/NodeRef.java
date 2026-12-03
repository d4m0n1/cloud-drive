package com.d4m0n1.clouddrive.files.service;

import com.d4m0n1.clouddrive.files.domain.Node;
import com.d4m0n1.clouddrive.files.domain.NodeStatus;
import com.d4m0n1.clouddrive.files.domain.NodeType;
import com.d4m0n1.clouddrive.files.web.NodeResponse;
import java.time.Instant;
import java.util.UUID;

public record NodeRef(
        UUID id,
        UUID ownerId,
        UUID parentId,
        NodeType type,
        String name,
        Long sizeBytes,
        String contentType,
        NodeStatus status,
        Instant createdAt,
        Instant updatedAt) {

    public static NodeRef from(Node node) {
        return new NodeRef(
                node.getId(),
                node.getOwnerId(),
                node.getParentId(),
                node.getType(),
                node.getName(),
                node.getSizeBytes(),
                node.getContentType(),
                node.getStatus(),
                node.getCreatedAt(),
                node.getUpdatedAt());
    }

    public NodeResponse toResponse() {
        return new NodeResponse(
                id, parentId, type, name, sizeBytes, contentType, createdAt, updatedAt, false);
    }
}
