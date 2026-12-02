package com.d4m0n1.clouddrive.auth;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.d4m0n1.clouddrive.MailTestConfiguration;
import com.d4m0n1.clouddrive.TestcontainersConfiguration;
import com.d4m0n1.clouddrive.auth.repository.EmailTokenRepository;
import com.d4m0n1.clouddrive.auth.repository.SessionRepository;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@Import({TestcontainersConfiguration.class, MailTestConfiguration.class})
@SpringBootTest(properties = {
        "cloud-drive.rate-limits.enabled=true",
        "cloud-drive.rate-limits.sign-in.per-ip=3",
        "cloud-drive.rate-limits.sign-in.ip-window=1m",
        "cloud-drive.rate-limits.sign-in.failures-before-backoff=3",
        "cloud-drive.rate-limits.sign-in.initial-backoff=1s",
        "cloud-drive.rate-limits.sign-in.max-backoff=15m",
        "cloud-drive.rate-limits.registration.per-ip=2",
        "cloud-drive.rate-limits.registration.ip-window=1h"
})
@AutoConfigureMockMvc
@Transactional
class AuthRateLimitIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private EmailTokenRepository tokens;

    @Autowired
    private SessionRepository sessions;

    @BeforeEach
    void clearData() {
        tokens.deleteAll();
        sessions.deleteAll();
        users.deleteAll();
    }

    @Test
    void loginEnforcesPerIpLimit() throws Exception {
        String registerIp = uniqueIp("10.0.0");
        String loginIp = uniqueIp("10.0.1");
        register("ip-limit@example.com", "IpLimit", "correct-horse", registerIp);

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(login("ip-limit@example.com", "wrong-password", loginIp))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(login("ip-limit@example.com", "wrong-password", loginIp))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.detail").value("Too many requests. Try again later."));
    }

    @Test
    void loginEnforcesAccountBackoffAfterFailures() throws Exception {
        String registerIp = uniqueIp("10.0.2");
        register("backoff@example.com", "BackoffUser", "correct-horse", registerIp);

        // Distinct IPs so the per-IP sign-in limit does not mask account backoff.
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(login("backoff@example.com", "wrong-password", uniqueIp("10.0.3")))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(login("backoff@example.com", "wrong-password", uniqueIp("10.0.3")))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.detail").value("Too many requests. Try again later."));
    }

    @Test
    void successfulLoginClearsBackoff() throws Exception {
        String registerIp = uniqueIp("10.0.4");
        register("clear-backoff@example.com", "ClearBackoff", "correct-horse", registerIp);

        mockMvc.perform(login("clear-backoff@example.com", "wrong-password", uniqueIp("10.0.5")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(login("clear-backoff@example.com", "wrong-password", uniqueIp("10.0.5")))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(login("clear-backoff@example.com", "correct-horse", uniqueIp("10.0.6")))
                .andExpect(status().isOk());

        mockMvc.perform(login("clear-backoff@example.com", "wrong-password", uniqueIp("10.0.6")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registerEnforcesPerIpLimit() throws Exception {
        String ip = uniqueIp("10.0.7");

        mockMvc.perform(registerRequest("reg-1@example.com", "RegOne", "correct-horse", ip))
                .andExpect(status().isCreated());
        mockMvc.perform(registerRequest("reg-2@example.com", "RegTwo", "correct-horse", ip))
                .andExpect(status().isCreated());
        mockMvc.perform(registerRequest("reg-3@example.com", "RegThree", "correct-horse", ip))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.detail").value("Too many requests. Try again later."));
    }

    private void register(String email, String nickname, String password, String ip) throws Exception {
        mockMvc.perform(registerRequest(email, nickname, password, ip))
                .andExpect(status().isCreated());
    }

    private MockHttpServletRequestBuilder registerRequest(
            String email, String nickname, String password, String ip) {
        return post("/api/v1/auth/register")
                .with(csrf())
                .header("X-Forwarded-For", ip)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "email": "%s",
                          "nickname": "%s",
                          "password": "%s"
                        }
                        """.formatted(email, nickname, password));
    }

    private MockHttpServletRequestBuilder login(String login, String password, String ip) {
        return post("/api/v1/auth/login")
                .with(csrf())
                .header("X-Forwarded-For", ip)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "login": "%s",
                          "password": "%s"
                        }
                        """.formatted(login, password));
    }

    private static String uniqueIp(String prefix) {
        long n = System.nanoTime() % 200 + 1;
        return prefix + "." + n;
    }
}
