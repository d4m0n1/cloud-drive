package com.d4m0n1.clouddrive.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.Length;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "sessions")
public class Session {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID userId;

    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] tokenHash;

    @JdbcTypeCode(SqlTypes.INET)
    @Column(nullable = false, columnDefinition = "inet")
    private String ip;

    @Column(nullable = false, length = Length.LONG32)
    private String userAgent;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant lastSeenAt;

    @Column(nullable = false)
    private Instant expiresAt;

    protected Session() {
    }

    public Session(
            UUID id,
            UUID userId,
            byte[] tokenHash,
            String ip,
            String userAgent,
            Instant createdAt,
            Instant expiresAt) {
        this.id = Objects.requireNonNull(id);
        this.userId = Objects.requireNonNull(userId);
        this.tokenHash = Objects.requireNonNull(tokenHash);
        this.ip = Objects.requireNonNull(ip);
        this.userAgent = Objects.requireNonNull(userAgent);
        this.createdAt = Objects.requireNonNull(createdAt);
        this.lastSeenAt = createdAt;
        this.expiresAt = Objects.requireNonNull(expiresAt);
    }

    public void touch(String ip, Instant lastSeenAt, Instant expiresAt) {
        this.ip = Objects.requireNonNull(ip);
        this.lastSeenAt = Objects.requireNonNull(lastSeenAt);
        this.expiresAt = Objects.requireNonNull(expiresAt);
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public byte[] getTokenHash() {
        return tokenHash;
    }

    public String getIp() {
        return ip;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastSeenAt() {
        return lastSeenAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
