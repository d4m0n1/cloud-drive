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
@Table(name = "public_links")
public class PublicLink {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID nodeId;

    @Column(nullable = false, length = Length.LONG32)
    private String token;

    @Column(nullable = false)
    private Instant createdAt;

    protected PublicLink() {
    }

    public PublicLink(UUID id, UUID nodeId, String token, Instant createdAt) {
        this.id = Objects.requireNonNull(id);
        this.nodeId = Objects.requireNonNull(nodeId);
        this.token = Objects.requireNonNull(token);
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public UUID getId() {
        return id;
    }

    public UUID getNodeId() {
        return nodeId;
    }

    public String getToken() {
        return token;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
