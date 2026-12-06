package com.d4m0n1.clouddrive.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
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
@Table(name = "users")
public class User {

    @Id
    private UUID id;

    @Column(nullable = false, length = Length.LONG32)
    private String email;

    @Column(nullable = false, length = Length.LONG32)
    private String nickname;

    @Column(nullable = false, length = Length.LONG32)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = Length.LONG32)
    private Role role;

    @Convert(converter = UserLocaleConverter.class)
    @Column(nullable = false, length = Length.LONG32)
    private UserLocale locale;

    private Instant emailConfirmedAt;

    private Instant blockedUntil;

    @Column(length = Length.LONG32)
    private String blockReason;

    @Column(nullable = false)
    private long baseQuotaBytes;

    @Column(nullable = false)
    private long usedBytes;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected User() {
    }

    public User(UUID id, String email, String nickname, String passwordHash, long baseQuotaBytes, Instant createdAt) {
        this.id = Objects.requireNonNull(id);
        this.email = Objects.requireNonNull(email);
        this.nickname = Objects.requireNonNull(nickname);
        this.passwordHash = Objects.requireNonNull(passwordHash);
        if (baseQuotaBytes < 0) {
            throw new IllegalArgumentException("baseQuotaBytes must be >= 0");
        }
        this.baseQuotaBytes = baseQuotaBytes;
        this.createdAt = Objects.requireNonNull(createdAt);
        this.updatedAt = createdAt;
        this.role = Role.USER;
        this.locale = UserLocale.RU;
        this.usedBytes = 0;
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getNickname() {
        return nickname;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public UserLocale getLocale() {
        return locale;
    }

    public Instant getEmailConfirmedAt() {
        return emailConfirmedAt;
    }

    public Instant getBlockedUntil() {
        return blockedUntil;
    }

    public String getBlockReason() {
        return blockReason;
    }

    public long getBaseQuotaBytes() {
        return baseQuotaBytes;
    }

    public long getUsedBytes() {
        return usedBytes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void confirmEmail(Instant confirmedAt) {
        Objects.requireNonNull(confirmedAt);
        if (emailConfirmedAt != null) {
            throw new IllegalStateException("Email is already confirmed");
        }
        this.emailConfirmedAt = confirmedAt;
        this.updatedAt = confirmedAt;
    }

    public void changePassword(String passwordHash, Instant now) {
        this.passwordHash = Objects.requireNonNull(passwordHash);
        this.updatedAt = Objects.requireNonNull(now);
    }

    public void changeEmail(String email, Instant now) {
        this.email = Objects.requireNonNull(email);
        this.emailConfirmedAt = now;
        this.updatedAt = Objects.requireNonNull(now);
    }

    public void changeNickname(String nickname, Instant now) {
        this.nickname = Objects.requireNonNull(nickname);
        this.updatedAt = Objects.requireNonNull(now);
    }

    public void changeLocale(UserLocale locale, Instant now) {
        this.locale = Objects.requireNonNull(locale);
        this.updatedAt = Objects.requireNonNull(now);
    }

    public void block(Instant until, String reason, Instant now) {
        this.blockedUntil = Objects.requireNonNull(until);
        this.blockReason = Objects.requireNonNull(reason);
        this.updatedAt = Objects.requireNonNull(now);
    }

    public boolean isBlocked(Instant now) {
        return blockedUntil != null && blockedUntil.isAfter(now);
    }

    public void addUsedBytes(long bytes, Instant now) {
        if (bytes < 0) {
            throw new IllegalArgumentException("bytes must be >= 0");
        }
        this.usedBytes += bytes;
        this.updatedAt = Objects.requireNonNull(now);
    }

    public void freeUsedBytes(long bytes, Instant now) {
        if (bytes < 0) {
            throw new IllegalArgumentException("bytes must be >= 0");
        }
        if (bytes > usedBytes) {
            throw new IllegalArgumentException("bytes exceeds usedBytes");
        }
        this.usedBytes -= bytes;
        this.updatedAt = Objects.requireNonNull(now);
    }
}
