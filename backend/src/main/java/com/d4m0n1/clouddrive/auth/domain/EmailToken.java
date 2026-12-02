package com.d4m0n1.clouddrive.auth.domain;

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
@Table(name = "email_tokens")
public class EmailToken {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = Length.LONG32)
    private EmailTokenType type;

    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] tokenHash;

    @Column(length = Length.LONG32)
    private String newEmail;

    @Column(length = Length.LONG32)
    private String newPasswordHash;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private Instant createdAt;

    protected EmailToken() {
    }

    public EmailToken(
            UUID id,
            UUID userId,
            EmailTokenType type,
            byte[] tokenHash,
            Instant expiresAt,
            Instant createdAt) {
        this(id, userId, type, tokenHash, expiresAt, createdAt, null, null);
    }

    public EmailToken(
            UUID id,
            UUID userId,
            EmailTokenType type,
            byte[] tokenHash,
            Instant expiresAt,
            Instant createdAt,
            String newEmail,
            String newPasswordHash) {
        this.id = Objects.requireNonNull(id);
        this.userId = Objects.requireNonNull(userId);
        this.type = Objects.requireNonNull(type);
        this.tokenHash = Objects.requireNonNull(tokenHash);
        this.expiresAt = Objects.requireNonNull(expiresAt);
        this.createdAt = Objects.requireNonNull(createdAt);
        this.newEmail = newEmail;
        this.newPasswordHash = newPasswordHash;
    }

    public void replace(byte[] tokenHash, Instant expiresAt, Instant createdAt) {
        replace(tokenHash, expiresAt, createdAt, null, null);
    }

    public void replace(
            byte[] tokenHash,
            Instant expiresAt,
            Instant createdAt,
            String newEmail,
            String newPasswordHash) {
        this.tokenHash = Objects.requireNonNull(tokenHash);
        this.expiresAt = Objects.requireNonNull(expiresAt);
        this.createdAt = Objects.requireNonNull(createdAt);
        this.newEmail = newEmail;
        this.newPasswordHash = newPasswordHash;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public EmailTokenType getType() {
        return type;
    }

    public byte[] getTokenHash() {
        return tokenHash;
    }

    public String getNewEmail() {
        return newEmail;
    }

    public String getNewPasswordHash() {
        return newPasswordHash;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
