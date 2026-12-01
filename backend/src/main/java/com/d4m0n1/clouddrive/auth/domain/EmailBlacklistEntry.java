package com.d4m0n1.clouddrive.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.Length;

@Entity
@Table(name = "email_blacklist")
public class EmailBlacklistEntry {

    @Id
    @Column(length = Length.LONG32)
    private String email;

    @Column(nullable = false, length = Length.LONG32)
    private String reason;

    @Column(nullable = false)
    private UUID createdBy;

    @Column(nullable = false)
    private Instant createdAt;

    protected EmailBlacklistEntry() {
    }

    public EmailBlacklistEntry(String email, String reason, UUID createdBy, Instant createdAt) {
        this.email = Objects.requireNonNull(email);
        this.reason = Objects.requireNonNull(reason);
        this.createdBy = Objects.requireNonNull(createdBy);
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public String getEmail() {
        return email;
    }

    public String getReason() {
        return reason;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
