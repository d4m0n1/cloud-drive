package com.d4m0n1.clouddrive.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.d4m0n1.clouddrive.MailTestConfiguration;
import com.d4m0n1.clouddrive.TestcontainersConfiguration;
import com.d4m0n1.clouddrive.auth.domain.EmailToken;
import com.d4m0n1.clouddrive.auth.domain.EmailTokenType;
import com.d4m0n1.clouddrive.auth.domain.Session;
import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.EmailTokenRepository;
import com.d4m0n1.clouddrive.auth.repository.SessionRepository;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.auth.service.AuthCleanupService;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import jakarta.persistence.EntityManager;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@Import({TestcontainersConfiguration.class, MailTestConfiguration.class})
@SpringBootTest(properties = "cloud-drive.cleanup.enabled=false")
@AutoConfigureMockMvc
@Transactional
class AuthCleanupIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private EmailTokenRepository tokens;

    @Autowired
    private SessionRepository sessions;

    @Autowired
    private AuthCleanupService cleanup;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void clearData() {
        tokens.deleteAll();
        sessions.deleteAll();
        users.deleteAll();
    }

    @Test
    void deletesUnconfirmedAccountsOlderThanTtl() throws Exception {
        register("old@example.com", "OldUser");
        register("fresh@example.com", "FreshUser");
        User oldUser = users.findByEmail("old@example.com").orElseThrow();
        UUID freshId = users.findByEmail("fresh@example.com").orElseThrow().getId();

        Instant stale = Instant.now().minus(25, ChronoUnit.HOURS);
        entityManager.clear();
        jdbc.update(
                "update users set created_at = ? where id = ?",
                java.sql.Timestamp.from(stale),
                oldUser.getId());

        int deleted = cleanup.cleanupUnconfirmedAccounts();

        assertThat(deleted).isEqualTo(1);
        assertThat(users.findByEmail("old@example.com")).isEmpty();
        assertThat(users.findByEmail("fresh@example.com")).isPresent();
        assertThat(users.findById(freshId)).isPresent();
    }

    @Test
    void keepsConfirmedAccountsEvenIfOld() throws Exception {
        register("confirmed@example.com", "Confirmed");
        User user = users.findByEmail("confirmed@example.com").orElseThrow();
        user.confirmEmail(Instant.now());
        users.saveAndFlush(user);

        Instant stale = Instant.now().minus(25, ChronoUnit.HOURS);
        entityManager.clear();
        jdbc.update(
                "update users set created_at = ? where id = ?",
                java.sql.Timestamp.from(stale),
                user.getId());

        int deleted = cleanup.cleanupUnconfirmedAccounts();

        assertThat(deleted).isZero();
        assertThat(users.findByEmail("confirmed@example.com")).isPresent();
    }

    @Test
    void deletesExpiredTokensAndSessions() throws Exception {
        register("damir@example.com", "Damir");
        User user = users.findByEmail("damir@example.com").orElseThrow();

        Instant past = Instant.now().minus(1, ChronoUnit.HOURS);
        Instant future = Instant.now().plus(1, ChronoUnit.HOURS);

        tokens.save(new EmailToken(
                UUID.randomUUID(),
                user.getId(),
                EmailTokenType.PASSWORD_RESET,
                randomHash(),
                past,
                past));
        tokens.save(new EmailToken(
                UUID.randomUUID(),
                user.getId(),
                EmailTokenType.ACCOUNT_DELETION,
                randomHash(),
                future,
                Instant.now()));

        sessions.save(new Session(
                UUID.randomUUID(),
                user.getId(),
                randomHash(),
                "127.0.0.1",
                "test",
                past,
                past));
        sessions.save(new Session(
                UUID.randomUUID(),
                user.getId(),
                randomHash(),
                "127.0.0.1",
                "test",
                Instant.now(),
                future));
        // Registration also created a live session.
        long sessionsBefore = sessions.count();
        long tokensBefore = tokens.count();

        assertThat(cleanup.cleanupExpiredTokens()).isEqualTo(1);
        assertThat(cleanup.cleanupExpiredSessions()).isEqualTo(1);
        assertThat(tokens.count()).isEqualTo(tokensBefore - 1);
        assertThat(sessions.count()).isEqualTo(sessionsBefore - 1);
    }

    private static byte[] randomHash() {
        byte[] hash = new byte[32];
        new SecureRandom().nextBytes(hash);
        return hash;
    }

    private void register(String email, String nickname) throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "nickname": "%s",
                                  "password": "correct-horse"
                                }
                                """.formatted(email, nickname)))
                .andExpect(status().isCreated());
    }
}
