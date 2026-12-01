package com.d4m0n1.clouddrive.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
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
                .andExpect(jsonPath("$.nickname").value("Damir"));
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
                .andExpect(jsonPath("$.email").value("damir@example.com"));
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

        Cookie second = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "login": "damir@example.com",
                                  "password": "correct-horse"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getCookie("cd_session");

        assertThat(sessions.count()).isEqualTo(2);

        mockMvc.perform(post("/api/v1/auth/logout-all").with(csrf()).cookie(first))
                .andExpect(status().isNoContent());

        assertThat(sessions.count()).isZero();
        mockMvc.perform(get("/api/v1/auth/me").cookie(second))
                .andExpect(status().isUnauthorized());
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
