package com.d4m0n1.clouddrive.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.d4m0n1.clouddrive.MailTestConfiguration;
import com.d4m0n1.clouddrive.MailTestConfiguration.RecordingMailClient;
import com.d4m0n1.clouddrive.TestcontainersConfiguration;
import com.d4m0n1.clouddrive.auth.domain.EmailTokenType;
import com.d4m0n1.clouddrive.auth.repository.EmailTokenRepository;
import com.d4m0n1.clouddrive.auth.repository.SessionRepository;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@Import({TestcontainersConfiguration.class, MailTestConfiguration.class})
@SpringBootTest(properties = {
        "cloud-drive.rate-limits.enabled=true",
        "cloud-drive.rate-limits.registration.per-ip=1000",
        "cloud-drive.rate-limits.sign-in.per-ip=1000",
        "cloud-drive.rate-limits.sign-in.failures-before-backoff=1000"
})
@AutoConfigureMockMvc
@Transactional
class PasswordRecoveryIntegrationTest {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("/reset-password#token=([A-Za-z0-9_-]+)");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private EmailTokenRepository tokens;

    @Autowired
    private SessionRepository sessions;

    @Autowired
    private RecordingMailClient mailClient;

    @BeforeEach
    void clearData() {
        tokens.deleteAll();
        sessions.deleteAll();
        users.deleteAll();
        mailClient.clear();
    }

    @Test
    void forgotPasswordAlwaysReturnsNoContent() throws Exception {
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "missing@example.com" }
                                """))
                .andExpect(status().isNoContent());

        assertThat(mailClient.size()).isZero();
        assertThat(tokens.count()).isZero();
    }

    @Test
    void forgotPasswordSendsMailForExistingUser() throws Exception {
        register("damir@example.com", "Damir", "correct-horse");
        mailClient.clear();

        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "Damir@Example.com" }
                                """))
                .andExpect(status().isNoContent());

        assertThat(mailClient.size()).isEqualTo(1);
        assertThat(mailClient.lastMessage().to()).isEqualTo("damir@example.com");
        assertThat(mailClient.lastMessage().subject()).isEqualTo("Reset your password");
        assertThat(mailClient.lastMessage().textBody()).contains("http://localhost:5173/reset-password#token=");
        assertThat(tokens.findAll())
                .anyMatch(token -> token.getType() == EmailTokenType.PASSWORD_RESET);
    }

    @Test
    void resetPasswordUpdatesPasswordAndEndsSessions() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse")
                .getResponse()
                .getCookie("cd_session");
        mailClient.clear();

        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "damir@example.com" }
                                """))
                .andExpect(status().isNoContent());

        String token = extractToken(mailClient.lastMessage().textBody());

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "%s",
                                  "newPassword": "new-correct-horse"
                                }
                                """.formatted(token)))
                .andExpect(status().isNoContent());

        assertThat(tokens.findAll())
                .noneMatch(emailToken -> emailToken.getType() == EmailTokenType.PASSWORD_RESET);
        assertThat(sessions.count()).isZero();
        mockMvc.perform(get("/api/v1/auth/me").cookie(session))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "login": "damir@example.com",
                                  "password": "correct-horse"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "login": "damir@example.com",
                                  "password": "new-correct-horse"
                                }
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void resetPasswordRejectsInvalidTokenAndBadPassword() throws Exception {
        register("damir@example.com", "Damir", "correct-horse");
        mailClient.clear();

        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "damir@example.com" }
                                """))
                .andExpect(status().isNoContent());

        String token = extractToken(mailClient.lastMessage().textBody());

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "not-a-real-token",
                                  "newPassword": "new-correct-horse"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid or expired reset link"));

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "%s",
                                  "newPassword": "damir@example.com"
                                }
                                """.formatted(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Password must not match the email or nickname"));
    }

    @Test
    void forgotPasswordEnforcesPerEmailRateLimit() throws Exception {
        // Unique email: RateLimitService is in-memory and survives @Transactional rollbacks.
        String email = "rate-limit-" + System.nanoTime() + "@example.com";
        register(email, "RateLimitUser", "correct-horse");

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/auth/forgot-password")
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    { "email": "%s" }
                                    """.formatted(email)))
                    .andExpect(status().isNoContent());
        }

        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s" }
                                """.formatted(email)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.detail").value("Too many requests. Try again later."));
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

    private static String extractToken(String body) {
        Matcher matcher = TOKEN_PATTERN.matcher(body);
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }
}
