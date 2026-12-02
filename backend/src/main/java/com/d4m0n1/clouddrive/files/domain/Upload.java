package com.d4m0n1.clouddrive.files.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.Length;

@Entity
@Table(name = "uploads")
public class Upload {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID ownerId;

    private UUID parentId;

    @Column(nullable = false, length = Length.LONG32)
    private String name;

    @Column(nullable = false)
    private long sizeBytes;

    @Column(nullable = false, length = Length.LONG32)
    private String contentType;

    @Column(nullable = false, length = Length.LONG32)
    private String storageKey;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private Instant createdAt;

    protected Upload() {
    }

    public Upload(
            UUID id,
            UUID ownerId,
            UUID parentId,
            String name,
            long sizeBytes,
            String contentType,
            String storageKey,
            Instant expiresAt,
            Instant createdAt) {
        if (sizeBytes < 0) {
            throw new IllegalArgumentException("sizeBytes must be >= 0");
        }
        this.id = Objects.requireNonNull(id);
        this.ownerId = Objects.requireNonNull(ownerId);
        this.parentId = parentId;
        this.name = Objects.requireNonNull(name);
        this.sizeBytes = sizeBytes;
        this.contentType = Objects.requireNonNull(contentType);
        this.storageKey = Objects.requireNonNull(storageKey);
        this.expiresAt = Objects.requireNonNull(expiresAt);
        this.createdAt = Objects.requireNonNull(createdAt);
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

    public String getName() {
        return name;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public String getContentType() {
        return contentType;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
