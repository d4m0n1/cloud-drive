package com.d4m0n1.clouddrive.files.web;

import com.d4m0n1.clouddrive.files.domain.Node;
import com.d4m0n1.clouddrive.files.domain.NodeType;
import java.time.Instant;
import java.util.UUID;

public record TrashItemResponse(
        UUID id,
        NodeType type,
        String name,
        Long sizeBytes,
        String contentType,
        Instant createdAt,
        Instant updatedAt,
        Instant trashedAt,
        Instant purgeAt,
        String originalPath) {

    public static TrashItemResponse from(Node node, Instant purgeAt, String originalPath) {
        return new TrashItemResponse(
                node.getId(),
                node.getType(),
                node.getName(),
                node.getSizeBytes(),
                node.getContentType(),
                node.getCreatedAt(),
                node.getUpdatedAt(),
                node.getTrashedAt(),
                purgeAt,
                originalPath);
    }
}
