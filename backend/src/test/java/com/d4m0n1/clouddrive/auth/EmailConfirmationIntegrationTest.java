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
import com.d4m0n1.clouddrive.auth.domain.User;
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
class EmailConfirmationIntegrationTest {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("/confirm#token=([A-Za-z0-9_-]+)");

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
    void registrationSendsConfirmationEmail() throws Exception {
        register("damir@example.com", "Damir");

        assertThat(mailClient.size()).isEqualTo(1);
        assertThat(mailClient.lastMessage().to()).isEqualTo("damir@example.com");
        assertThat(mailClient.lastMessage().subject()).isEqualTo("Confirm your email");
        assertThat(mailClient.lastMessage().textBody()).contains("http://localhost:5173/confirm#token=");
        assertThat(tokens.count()).isEqualTo(1);
    }

    @Test
    void confirmsEmailWithTokenFromMail() throws Exception {
        Cookie session = register("damir@example.com", "Damir");
        String token = extractToken(mailClient.lastMessage().textBody());

        mockMvc.perform(post("/api/v1/auth/confirm-email")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "%s" }
                                """.formatted(token)))
                .andExpect(status().isNoContent());

        User user = users.findAll().getFirst();
        assertThat(user.getEmailConfirmedAt()).isNotNull();
        assertThat(tokens.count()).isZero();

        mockMvc.perform(get("/api/v1/auth/me").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailConfirmedAt").isNotEmpty())
                .andExpect(jsonPath("$.locale").value("ru"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    void rejectsInvalidToken() throws Exception {
        mockMvc.perform(post("/api/v1/auth/confirm-email")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "not-a-real-token" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid or expired confirmation link"));
    }

    @Test
    void rejectsSecondConfirmation() throws Exception {
        register("damir@example.com", "Damir");
        String token = extractToken(mailClient.lastMessage().textBody());

        mockMvc.perform(post("/api/v1/auth/confirm-email")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "%s" }
                                """.formatted(token)))
                .andExpect(status().isNoContent());

        // Token is deleted after use; a second attempt with the same token is invalid.
        mockMvc.perform(post("/api/v1/auth/confirm-email")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "%s" }
                                """.formatted(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid or expired confirmation link"));
    }

    @Test
    void resendConfirmationReplacesTokenAndSendsMail() throws Exception {
        Cookie session = register("damir@example.com", "Damir");
        String firstToken = extractToken(mailClient.lastMessage().textBody());
        mailClient.clear();

        mockMvc.perform(post("/api/v1/auth/resend-confirmation").with(csrf()).cookie(session))
                .andExpect(status().isNoContent());

        assertThat(mailClient.size()).isEqualTo(1);
        String secondToken = extractToken(mailClient.lastMessage().textBody());
        assertThat(secondToken).isNotEqualTo(firstToken);
        assertThat(tokens.count()).isEqualTo(1);

        mockMvc.perform(post("/api/v1/auth/confirm-email")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "%s" }
                                """.formatted(firstToken)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/auth/confirm-email")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "%s" }
                                """.formatted(secondToken)))
                .andExpect(status().isNoContent());
    }

    @Test
    void resendConfirmationRejectsWhenAlreadyConfirmed() throws Exception {
        Cookie session = register("damir@example.com", "Damir");
        String token = extractToken(mailClient.lastMessage().textBody());

        mockMvc.perform(post("/api/v1/auth/confirm-email")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "%s" }
                                """.formatted(token)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/resend-confirmation").with(csrf()).cookie(session))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Email already confirmed"));
    }

    @Test
    void resendConfirmationEnforcesPerMinuteLimit() throws Exception {
        Cookie session = register("damir@example.com", "Damir");

        mockMvc.perform(post("/api/v1/auth/resend-confirmation").with(csrf()).cookie(session))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/resend-confirmation").with(csrf()).cookie(session))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.detail").value("Too many requests. Try again later."));
    }

    private Cookie register(String email, String nickname) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "nickname": "%s",
                                  "password": "correct-horse"
                                }
                                """.formatted(email, nickname)))
                .andExpect(status().isCreated())
                .andReturn();
        return result.getResponse().getCookie("cd_session");
    }

    private static String extractToken(String body) {
        Matcher matcher = TOKEN_PATTERN.matcher(body);
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }
}
