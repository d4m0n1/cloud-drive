package com.d4m0n1.clouddrive.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.d4m0n1.clouddrive.MailTestConfiguration;
import com.d4m0n1.clouddrive.TestcontainersConfiguration;
import com.d4m0n1.clouddrive.auth.domain.EmailBlacklistEntry;
import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.EmailBlacklistRepository;
import com.d4m0n1.clouddrive.auth.repository.EmailTokenRepository;
import com.d4m0n1.clouddrive.auth.repository.SessionRepository;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.files.domain.Node;
import com.d4m0n1.clouddrive.files.domain.NodeStatus;
import com.d4m0n1.clouddrive.files.domain.NodeType;
import com.d4m0n1.clouddrive.files.repository.NodeRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@Import({TestcontainersConfiguration.class, MailTestConfiguration.class})
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RegistrationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private EmailBlacklistRepository emailBlacklist;

    @Autowired
    private EmailTokenRepository tokens;

    @Autowired
    private SessionRepository sessions;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private NodeRepository nodes;

    @BeforeEach
    void clearData() {
        tokens.deleteAll();
        sessions.deleteAll();
        nodes.deleteAll();
        users.deleteAll();
        emailBlacklist.deleteAll();
    }

    @Test
    void registersUser() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": " Damir@Example.com ",
                                  "nickname": "Damir",
                                  "password": "correct-horse"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("damir@example.com"))
                .andExpect(jsonPath("$.nickname").value("Damir"))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.emailConfirmedAt").isEmpty())
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.locale").value("ru"));

        User saved = users.findAll().getFirst();
        assertThat(saved.getEmail()).isEqualTo("damir@example.com");
        assertThat(saved.getNickname()).isEqualTo("Damir");
        assertThat(saved.getEmailConfirmedAt()).isNull();
        assertThat(saved.getLocale().code()).isEqualTo("ru");
        assertThat(saved.getBaseQuotaBytes()).isEqualTo(500_000_000L);
        assertThat(passwordEncoder.matches("correct-horse", saved.getPasswordHash())).isTrue();

        Node root = nodes.findByOwnerIdAndParentIdIsNullAndTrashedAtIsNull(saved.getId()).orElseThrow();
        assertThat(root.getType()).isEqualTo(NodeType.FOLDER);
        assertThat(root.getName()).isEmpty();
        assertThat(root.getStatus()).isEqualTo(NodeStatus.ACTIVE);
        assertThat(root.getId().version()).isEqualTo(7);
    }

    @Test
    void rejectsTakenEmail() throws Exception {
        users.save(new User(
                UUID.randomUUID(),
                "damir@example.com",
                "existing",
                passwordEncoder.encode("correct-horse"),
                500_000_000L,
                Instant.parse("2026-11-30T12:00:00Z")));

        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "damir@example.com",
                                  "nickname": "Damir",
                                  "password": "correct-horse"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Email is already taken"));
    }

    @Test
    void rejectsTakenNicknameIgnoringCase() throws Exception {
        users.save(new User(
                UUID.randomUUID(),
                "other@example.com",
                "Damir",
                passwordEncoder.encode("correct-horse"),
                500_000_000L,
                Instant.parse("2026-11-30T12:00:00Z")));

        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "new@example.com",
                                  "nickname": "damir",
                                  "password": "correct-horse"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Nickname is already taken"));
    }

    @Test
    void rejectsBlacklistedEmail() throws Exception {
        emailBlacklist.save(new EmailBlacklistEntry(
                "blocked@example.com",
                "abuse",
                UUID.randomUUID(),
                Instant.parse("2026-11-30T12:00:00Z")));

        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "blocked@example.com",
                                  "nickname": "Damir",
                                  "password": "correct-horse"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Registration with this email is not allowed"));
    }

    @Test
    void rejectsPasswordMatchingNickname() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "damir@example.com",
                                  "nickname": "DamirUser",
                                  "password": "damiruser"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Password must not match the email or nickname"));
    }

    @Test
    void rejectsPasswordMatchingEmail() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "damir@example.com",
                                  "nickname": "Damir",
                                  "password": "Damir@Example.com"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Password must not match the email or nickname"));
    }

    @Test
    void rejectsInvalidNickname() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "damir@example.com",
                                  "nickname": "ab",
                                  "password": "correct-horse"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }
}
