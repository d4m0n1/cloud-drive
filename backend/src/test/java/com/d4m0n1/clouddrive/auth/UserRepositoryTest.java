package com.d4m0n1.clouddrive.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.d4m0n1.clouddrive.TestcontainersConfiguration;
import com.d4m0n1.clouddrive.auth.domain.Role;
import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.domain.UserLocale;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.common.QuotaProperties;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class UserRepositoryTest {

    @Autowired
    private UserRepository users;

    @Autowired
    private QuotaProperties quota;

    @Test
    void freeQuotaIsFiveHundredDecimalMegabytes() {
        assertThat(quota.freeBytes()).isEqualTo(500_000_000L);
    }

    @Test
    void savesAndReadsUser() {
        Instant now = Instant.parse("2026-11-30T12:00:00Z");
        User user = new User(
                UUID.randomUUID(),
                "damir@example.com",
                "Damir",
                "hash",
                quota.freeBytes(),
                now);

        users.saveAndFlush(user);

        User loaded = users.findById(user.getId()).orElseThrow();
        assertThat(loaded.getEmail()).isEqualTo("damir@example.com");
        assertThat(loaded.getNickname()).isEqualTo("Damir");
        assertThat(loaded.getPasswordHash()).isEqualTo("hash");
        assertThat(loaded.getRole()).isEqualTo(Role.USER);
        assertThat(loaded.getLocale()).isEqualTo(UserLocale.RU);
        assertThat(loaded.getLocale().code()).isEqualTo("ru");
        assertThat(loaded.getEmailConfirmedAt()).isNull();
        assertThat(loaded.getBlockedUntil()).isNull();
        assertThat(loaded.getBlockReason()).isNull();
        assertThat(loaded.getBaseQuotaBytes()).isEqualTo(500_000_000L);
        assertThat(loaded.getUsedBytes()).isZero();
        assertThat(loaded.getCreatedAt()).isEqualTo(now);
        assertThat(loaded.getUpdatedAt()).isEqualTo(now);
    }
}
