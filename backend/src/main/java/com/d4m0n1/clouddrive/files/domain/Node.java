package com.d4m0n1.clouddrive.files.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.Length;

@Entity
@Table(name = "nodes")
public class Node {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID ownerId;

    private UUID parentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = Length.LONG32)
    private NodeType type;

    @Column(nullable = false, length = Length.LONG32)
    private String name;

    private Long sizeBytes;

    @Column(length = Length.LONG32)
    private String contentType;

    @Column(length = Length.LONG32)
    private String storageKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = Length.LONG32)
    private NodeStatus status;

    private Instant trashedAt;

    private UUID trashedFromId;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected Node() {
    }

    public static Node rootFolder(UUID id, UUID ownerId, Instant createdAt) {
        Node node = new Node();
        node.id = Objects.requireNonNull(id);
        node.ownerId = Objects.requireNonNull(ownerId);
        node.parentId = null;
        node.type = NodeType.FOLDER;
        node.name = "";
        node.status = NodeStatus.ACTIVE;
        node.createdAt = Objects.requireNonNull(createdAt);
        node.updatedAt = createdAt;
        return node;
    }

    public static Node folder(UUID id, UUID ownerId, UUID parentId, String name, Instant createdAt) {
        Node node = new Node();
        node.id = Objects.requireNonNull(id);
        node.ownerId = Objects.requireNonNull(ownerId);
        node.parentId = Objects.requireNonNull(parentId);
        node.type = NodeType.FOLDER;
        node.name = Objects.requireNonNull(name);
        node.status = NodeStatus.ACTIVE;
        node.createdAt = Objects.requireNonNull(createdAt);
        node.updatedAt = createdAt;
        return node;
    }

    public static Node file(
            UUID id,
            UUID ownerId,
            UUID parentId,
            String name,
            long sizeBytes,
            String contentType,
            String storageKey,
            Instant createdAt) {
        if (sizeBytes < 0) {
            throw new IllegalArgumentException("sizeBytes must be >= 0");
        }
        Node node = new Node();
        node.id = Objects.requireNonNull(id);
        node.ownerId = Objects.requireNonNull(ownerId);
        node.parentId = Objects.requireNonNull(parentId);
        node.type = NodeType.FILE;
        node.name = Objects.requireNonNull(name);
        node.sizeBytes = sizeBytes;
        node.contentType = Objects.requireNonNull(contentType);
        node.storageKey = Objects.requireNonNull(storageKey);
        node.status = NodeStatus.ACTIVE;
        node.createdAt = Objects.requireNonNull(createdAt);
        node.updatedAt = createdAt;
        return node;
    }

    public void rename(String name, Instant updatedAt) {
        if (isRoot()) {
            throw new IllegalStateException("Root folder cannot be renamed");
        }
        this.name = Objects.requireNonNull(name);
        this.updatedAt = Objects.requireNonNull(updatedAt);
    }

    public void moveTo(UUID parentId, Instant updatedAt) {
        if (isRoot()) {
            throw new IllegalStateException("Root folder cannot be moved");
        }
        this.parentId = Objects.requireNonNull(parentId);
        this.updatedAt = Objects.requireNonNull(updatedAt);
    }

    public void moveToTrash(UUID trashedFromId, Instant now) {
        if (isRoot()) {
            throw new IllegalStateException("Root folder cannot be deleted");
        }
        this.trashedFromId = Objects.requireNonNull(trashedFromId);
        this.parentId = null;
        this.trashedAt = Objects.requireNonNull(now);
        this.status = NodeStatus.TRASHED;
        this.updatedAt = now;
    }

    public void markTrashedContents(Instant now) {
        this.status = NodeStatus.TRASHED;
        this.updatedAt = Objects.requireNonNull(now);
    }

    public void restoreTo(UUID parentId, String name, Instant now) {
        this.parentId = Objects.requireNonNull(parentId);
        this.name = Objects.requireNonNull(name);
        this.trashedAt = null;
        this.trashedFromId = null;
        this.status = NodeStatus.ACTIVE;
        this.updatedAt = Objects.requireNonNull(now);
    }

    public void markActiveContents(Instant now) {
        this.status = NodeStatus.ACTIVE;
        this.updatedAt = Objects.requireNonNull(now);
    }

    public boolean isRoot() {
        return parentId == null && trashedAt == null;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public UUID getParentId() {
        return parentId;
    }

    public NodeType getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public Long getSizeBytes() {
        return sizeBytes;
    }

    public String getContentType() {
        return contentType;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public NodeStatus getStatus() {
        return status;
    }

    public Instant getTrashedAt() {
        return trashedAt;
    }

    public UUID getTrashedFromId() {
        return trashedFromId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
