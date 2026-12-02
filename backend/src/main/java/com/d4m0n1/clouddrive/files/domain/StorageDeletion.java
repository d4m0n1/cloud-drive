package com.d4m0n1.clouddrive.files.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import org.hibernate.Length;

@Entity
@Table(name = "storage_deletions")
public class StorageDeletion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = Length.LONG32)
    private String storageKey;

    @Column(nullable = false)
    private long sizeBytes;

    @Column(nullable = false)
    private int attempts;

    @Column(nullable = false)
    private Instant nextAttemptAt;

    @Column(length = Length.LONG32)
    private String lastError;

    @Column(nullable = false)
    private Instant createdAt;

    protected StorageDeletion() {
    }

    public StorageDeletion(String storageKey, long sizeBytes, Instant createdAt) {
        if (sizeBytes < 0) {
            throw new IllegalArgumentException("sizeBytes must be >= 0");
        }
        this.storageKey = Objects.requireNonNull(storageKey);
        this.sizeBytes = sizeBytes;
        this.attempts = 0;
        this.nextAttemptAt = Objects.requireNonNull(createdAt);
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void recordFailure(String error, Instant nextAttemptAt) {
        this.attempts++;
        this.lastError = error;
        this.nextAttemptAt = Objects.requireNonNull(nextAttemptAt);
    }
}
