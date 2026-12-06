package com.d4m0n1.clouddrive.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.d4m0n1.clouddrive.MailTestConfiguration;
import com.d4m0n1.clouddrive.MailTestConfiguration.RecordingMailClient;
import com.d4m0n1.clouddrive.TestcontainersConfiguration;
import com.d4m0n1.clouddrive.auth.domain.EmailTokenType;
import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.domain.UserLocale;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@Import({TestcontainersConfiguration.class, MailTestConfiguration.class})
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AccountSettingsIntegrationTest {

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
    void changePasswordRejectsWrongCurrentPassword() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse")
                .getResponse()
                .getCookie("cd_session");

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "wrong-password",
                                  "newPassword": "new-correct-horse"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid current password"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "login": "damir@example.com",
                                  "password": "correct-horse"
                                }
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void changePasswordKeepsCurrentSessionAndRevokesOthers() throws Exception {
        Cookie first = register("damir@example.com", "Damir", "correct-horse")
                .getResponse()
                .getCookie("cd_session");
        Cookie second = login("damir@example.com", "correct-horse");
        mailClient.clear();

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .with(csrf())
                        .cookie(second)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "correct-horse",
                                  "newPassword": "new-correct-horse"
                                }
                                """))
                .andExpect(status().isNoContent());

        String token = extractToken(mailClient.lastMessage().textBody());
        assertThat(mailClient.lastMessage().subject()).isEqualTo("Confirm password change");

        mockMvc.perform(post("/api/v1/auth/confirm-password-change")
                        .with(csrf())
                        .cookie(second)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "%s" }
                                """.formatted(token)))
                .andExpect(status().isNoContent());

        assertThat(sessions.count()).isEqualTo(1);
        mockMvc.perform(get("/api/v1/auth/me").cookie(first))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/auth/me").cookie(second))
                .andExpect(status().isOk());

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
    void changeEmailSendsLinkToNewAddressAndNotifiesOld() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse")
                .getResponse()
                .getCookie("cd_session");
        mailClient.clear();

        mockMvc.perform(post("/api/v1/auth/change-email")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "newEmail": "new@example.com" }
                                """))
                .andExpect(status().isNoContent());

        assertThat(mailClient.size()).isEqualTo(1);
        assertThat(mailClient.lastMessage().to()).isEqualTo("new@example.com");
        String token = extractToken(mailClient.lastMessage().textBody());

        mockMvc.perform(post("/api/v1/auth/confirm-email-change")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "%s" }
                                """.formatted(token)))
                .andExpect(status().isNoContent());

        User user = users.findAll().getFirst();
        assertThat(user.getEmail()).isEqualTo("new@example.com");
        assertThat(user.getEmailConfirmedAt()).isNotNull();
        assertThat(mailClient.size()).isEqualTo(2);
        assertThat(mailClient.lastMessage().to()).isEqualTo("damir@example.com");
        assertThat(mailClient.lastMessage().subject()).isEqualTo("Your email was changed");
        assertThat(tokens.findAll())
                .noneMatch(emailToken -> emailToken.getType() == EmailTokenType.EMAIL_CHANGE);
    }

    @Test
    void deleteAccountRemovesUserAfterConfirmation() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse")
                .getResponse()
                .getCookie("cd_session");
        mailClient.clear();

        mockMvc.perform(post("/api/v1/auth/delete-account")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "password": "correct-horse" }
                                """))
                .andExpect(status().isNoContent());

        String token = extractToken(mailClient.lastMessage().textBody());

        mockMvc.perform(post("/api/v1/auth/confirm-account-deletion")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "%s" }
                                """.formatted(token)))
                .andExpect(status().isNoContent());

        assertThat(users.count()).isZero();
        assertThat(sessions.count()).isZero();
        assertThat(tokens.count()).isZero();
        mockMvc.perform(get("/api/v1/auth/me").cookie(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void changeNicknameUpdatesImmediately() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse")
                .getResponse()
                .getCookie("cd_session");
        register("other@example.com", "Other", "correct-horse");

        mockMvc.perform(patch("/api/v1/auth/nickname")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nickname": "Other" }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Nickname is already taken"));

        mockMvc.perform(patch("/api/v1/auth/nickname")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nickname": "Damir2" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("Damir2"))
                .andExpect(jsonPath("$.email").value("damir@example.com"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.locale").value("ru"));

        assertThat(users.findByNicknameIgnoreCase("Damir")).isEmpty();
        assertThat(users.findByNicknameIgnoreCase("Damir2")).isPresent();
    }

    @Test
    void changeLocaleUpdatesAccount() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse")
                .getResponse()
                .getCookie("cd_session");

        mockMvc.perform(patch("/api/v1/auth/locale")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "locale": "en" }
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/api/v1/auth/locale")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "locale": "de" }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/v1/auth/locale")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "locale": "en" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locale").value("en"))
                .andExpect(jsonPath("$.nickname").value("Damir"));

        mockMvc.perform(get("/api/v1/auth/me").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locale").value("en"));

        mockMvc.perform(patch("/api/v1/auth/locale")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "locale": "en" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locale").value("en"));

        assertThat(users.findByNicknameIgnoreCase("Damir").orElseThrow().getLocale())
                .isEqualTo(UserLocale.EN);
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
