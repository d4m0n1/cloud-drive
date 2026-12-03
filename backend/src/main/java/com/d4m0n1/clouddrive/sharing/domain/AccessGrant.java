package com.d4m0n1.clouddrive.sharing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.Length;

@Entity
@Table(name = "access_grants")
public class AccessGrant {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID nodeId;

    private UUID granteeId;

    @Column(length = Length.LONG32)
    private String granteeEmail;

    private Instant expiresAt;

    @Column(nullable = false)
    private Instant createdAt;

    protected AccessGrant() {
    }

    public static AccessGrant forUser(UUID id, UUID nodeId, UUID granteeId, Instant createdAt) {
        AccessGrant grant = new AccessGrant();
        grant.id = Objects.requireNonNull(id);
        grant.nodeId = Objects.requireNonNull(nodeId);
        grant.granteeId = Objects.requireNonNull(granteeId);
        grant.createdAt = Objects.requireNonNull(createdAt);
        return grant;
    }

    public static AccessGrant forEmail(UUID id, UUID nodeId, String email, Instant expiresAt, Instant createdAt) {
        AccessGrant grant = new AccessGrant();
        grant.id = Objects.requireNonNull(id);
        grant.nodeId = Objects.requireNonNull(nodeId);
        grant.granteeEmail = Objects.requireNonNull(email);
        grant.expiresAt = Objects.requireNonNull(expiresAt);
        grant.createdAt = Objects.requireNonNull(createdAt);
        return grant;
    }

    public void claim(UUID userId) {
        this.granteeId = Objects.requireNonNull(userId);
        this.granteeEmail = null;
        this.expiresAt = null;
    }

    public UUID getId() {
        return id;
    }

    public UUID getNodeId() {
        return nodeId;
    }

    public UUID getGranteeId() {
        return granteeId;
    }

    public String getGranteeEmail() {
        return granteeEmail;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
