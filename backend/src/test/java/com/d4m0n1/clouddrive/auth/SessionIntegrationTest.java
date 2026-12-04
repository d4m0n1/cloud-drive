package com.d4m0n1.clouddrive.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.d4m0n1.clouddrive.MailTestConfiguration;
import com.d4m0n1.clouddrive.TestcontainersConfiguration;
import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.EmailTokenRepository;
import com.d4m0n1.clouddrive.auth.repository.SessionRepository;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Import({TestcontainersConfiguration.class, MailTestConfiguration.class})
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SessionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private SessionRepository sessions;

    @Autowired
    private EmailTokenRepository tokens;

    @Autowired
    private JsonMapper jsonMapper;

    @BeforeEach
    void clearData() {
        tokens.deleteAll();
        sessions.deleteAll();
        users.deleteAll();
    }

    @Test
    void registrationCreatesSessionCookie() throws Exception {
        MvcResult result = register("damir@example.com", "Damir", "correct-horse");

        Cookie sessionCookie = result.getResponse().getCookie("cd_session");
        assertThat(sessionCookie).isNotNull();
        assertThat(sessionCookie.getValue()).isNotBlank();
        assertThat(sessionCookie.isHttpOnly()).isTrue();
        assertThat(sessions.count()).isEqualTo(1);

        mockMvc.perform(get("/api/v1/auth/me").cookie(sessionCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("damir@example.com"))
                .andExpect(jsonPath("$.nickname").value("Damir"))
                .andExpect(jsonPath("$.emailConfirmedAt").isEmpty())
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.locale").value("ru"));
    }

    @Test
    void loginWithEmailAndNickname() throws Exception {
        register("damir@example.com", "Damir", "correct-horse");
        sessions.deleteAll();

        MvcResult emailLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "login": "Damir@Example.com",
                                  "password": "correct-horse"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("Damir"))
                .andExpect(jsonPath("$.emailConfirmedAt").isEmpty())
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.locale").value("ru"))
                .andReturn();

        assertThat(emailLogin.getResponse().getCookie("cd_session")).isNotNull();

        sessions.deleteAll();

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "login": "damir",
                                  "password": "correct-horse"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("damir@example.com"))
                .andExpect(jsonPath("$.locale").value("ru"));
    }

    @Test
    void loginRejectsInvalidPassword() throws Exception {
        register("damir@example.com", "Damir", "correct-horse");

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "login": "damir@example.com",
                                  "password": "wrong-password"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid login or password"));
    }

    @Test
    void loginRejectsBlockedUser() throws Exception {
        register("damir@example.com", "Damir", "correct-horse");
        User user = users.findAll().getFirst();
        user.block(
                Instant.parse("2099-01-01T00:00:00Z"),
                "abuse",
                Instant.parse("2026-12-01T12:00:00Z"));
        users.save(user);
        sessions.deleteAll();

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "login": "damir@example.com",
                                  "password": "correct-horse"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Account is blocked"))
                .andExpect(jsonPath("$.blockedUntil").value("2099-01-01T00:00:00Z"))
                .andExpect(jsonPath("$.blockReason").value("abuse"));
    }

    @Test
    void logoutEndsCurrentSession() throws Exception {
        Cookie sessionCookie = register("damir@example.com", "Damir", "correct-horse")
                .getResponse()
                .getCookie("cd_session");

        mockMvc.perform(post("/api/v1/auth/logout").with(csrf()).cookie(sessionCookie))
                .andExpect(status().isNoContent());

        assertThat(sessions.count()).isZero();
        mockMvc.perform(get("/api/v1/auth/me").cookie(sessionCookie))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutAllEndsEverySession() throws Exception {
        Cookie first = register("damir@example.com", "Damir", "correct-horse")
                .getResponse()
                .getCookie("cd_session");

        Cookie second = login("damir@example.com", "correct-horse");

        assertThat(sessions.count()).isEqualTo(2);

        mockMvc.perform(post("/api/v1/auth/logout-all").with(csrf()).cookie(first))
                .andExpect(status().isNoContent());

        assertThat(sessions.count()).isZero();
        mockMvc.perform(get("/api/v1/auth/me").cookie(second))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listSessionsMarksCurrent() throws Exception {
        Cookie first = register("damir@example.com", "Damir", "correct-horse")
                .getResponse()
                .getCookie("cd_session");
        Cookie second = login("damir@example.com", "correct-horse");

        mockMvc.perform(get("/api/v1/auth/sessions").cookie(second))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.current == true)].id").isNotEmpty())
                .andExpect(jsonPath("$[?(@.current == false)].id").isNotEmpty())
                .andExpect(jsonPath("$[0].ip").exists())
                .andExpect(jsonPath("$[0].userAgent").exists())
                .andExpect(jsonPath("$[0].createdAt").exists())
                .andExpect(jsonPath("$[0].lastSeenAt").exists());

        mockMvc.perform(get("/api/v1/auth/sessions").cookie(first))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void revokeOtherSessionKeepsCurrent() throws Exception {
        Cookie first = register("damir@example.com", "Damir", "correct-horse")
                .getResponse()
                .getCookie("cd_session");
        Cookie second = login("damir@example.com", "correct-horse");

        UUID currentId = currentSessionId(second);
        UUID firstSessionId = sessions.findAll().stream()
                .filter(session -> !session.getId().equals(currentId))
                .findFirst()
                .orElseThrow()
                .getId();

        mockMvc.perform(delete("/api/v1/auth/sessions/{id}", firstSessionId)
                        .with(csrf())
                        .cookie(second))
                .andExpect(status().isNoContent());

        assertThat(sessions.count()).isEqualTo(1);
        mockMvc.perform(get("/api/v1/auth/me").cookie(first))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/auth/me").cookie(second))
                .andExpect(status().isOk());
    }

    @Test
    void revokeCurrentSessionClearsCookie() throws Exception {
        Cookie sessionCookie = register("damir@example.com", "Damir", "correct-horse")
                .getResponse()
                .getCookie("cd_session");
        UUID sessionId = currentSessionId(sessionCookie);

        MvcResult result = mockMvc.perform(delete("/api/v1/auth/sessions/{id}", sessionId)
                        .with(csrf())
                        .cookie(sessionCookie))
                .andExpect(status().isNoContent())
                .andReturn();

        Cookie cleared = result.getResponse().getCookie("cd_session");
        assertThat(cleared).isNotNull();
        assertThat(cleared.getValue()).isEmpty();
        assertThat(sessions.count()).isZero();
        mockMvc.perform(get("/api/v1/auth/me").cookie(sessionCookie))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void stateChangingRequestWithoutCsrfIsRejected() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse")
                .getResponse()
                .getCookie("cd_session");

        mockMvc.perform(post("/api/v1/auth/logout").cookie(session))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/auth/me").cookie(session))
                .andExpect(status().isOk());
    }

    @Test
    void revokeUnknownOrForeignSessionReturnsNotFound() throws Exception {
        Cookie sessionCookie = register("damir@example.com", "Damir", "correct-horse")
                .getResponse()
                .getCookie("cd_session");
        Cookie otherUser = register("other@example.com", "Other", "correct-horse")
                .getResponse()
                .getCookie("cd_session");
        UUID foreignSessionId = currentSessionId(otherUser);

        mockMvc.perform(delete("/api/v1/auth/sessions/{id}", foreignSessionId)
                        .with(csrf())
                        .cookie(sessionCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Session not found"));

        mockMvc.perform(delete("/api/v1/auth/sessions/{id}", UUID.randomUUID())
                        .with(csrf())
                        .cookie(sessionCookie))
                .andExpect(status().isNotFound());
    }

    private Cookie login(String login, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "login": "%s",
                                  "password": "%s"
                                }
                                """.formatted(login, password)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getCookie("cd_session");
    }

    private UUID currentSessionId(Cookie sessionCookie) throws Exception {
        String body = mockMvc.perform(get("/api/v1/auth/sessions").cookie(sessionCookie))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        for (JsonNode node : jsonMapper.readTree(body)) {
            if (node.path("current").asBoolean()) {
                return UUID.fromString(node.path("id").asString());
            }
        }
        throw new IllegalStateException("Current session not found in list response");
    }

    private MvcResult register(String email, String nickname, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "nickname": "%s",
                                  "password": "%s"
                                }
                                """.formatted(email, nickname, password)))
                .andExpect(status().isCreated())
                .andReturn();
    }
}
