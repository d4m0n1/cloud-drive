package com.d4m0n1.clouddrive.sharing;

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
import com.d4m0n1.clouddrive.auth.repository.EmailTokenRepository;
import com.d4m0n1.clouddrive.auth.repository.SessionRepository;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.files.repository.NodeRepository;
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
import tools.jackson.databind.json.JsonMapper;

@Import({TestcontainersConfiguration.class, MailTestConfiguration.class})
@SpringBootTest(properties = {
        "cloud-drive.rate-limits.enabled=true",
        "cloud-drive.rate-limits.registration.per-ip=1000",
        "cloud-drive.rate-limits.sign-in.per-ip=1000",
        "cloud-drive.rate-limits.sign-in.failures-before-backoff=1000",
        "cloud-drive.rate-limits.sharing.links-per-day=1",
        "cloud-drive.rate-limits.sharing.email-grants-per-day=1"
})
@AutoConfigureMockMvc
@Transactional
class SharingRateLimitIntegrationTest {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("/confirm#token=([A-Za-z0-9_-]+)");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private SessionRepository sessions;

    @Autowired
    private EmailTokenRepository tokens;

    @Autowired
    private NodeRepository nodes;

    @Autowired
    private RecordingMailClient mailClient;

    @Autowired
    private JsonMapper jsonMapper;

    @BeforeEach
    void clearData() {
        tokens.deleteAll();
        sessions.deleteAll();
        nodes.deleteAll();
        users.deleteAll();
        mailClient.clear();
    }

    @Test
    void limitsNewLinksAndEmailGrants() throws Exception {
        Cookie owner = registerAndConfirm("owner@example.com", "Owner");
        registerAndConfirm("known@example.com", "Known");
        String rootId = jsonMapper.readTree(mockMvc.perform(get("/api/v1/nodes/root").cookie(owner))
                .andReturn()
                .getResponse()
                .getContentAsString())
                .get("id")
                .asString();
        String firstId = createFolder(owner, rootId, "First");
        String secondId = createFolder(owner, rootId, "Second");

        mockMvc.perform(post("/api/v1/nodes/" + firstId + "/link").with(csrf()).cookie(owner))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/nodes/" + firstId + "/link").with(csrf()).cookie(owner))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/nodes/" + secondId + "/link").with(csrf()).cookie(owner))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));

        mockMvc.perform(post("/api/v1/nodes/" + firstId + "/grants")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipient":"Known"}
                                """))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/nodes/" + firstId + "/grants")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipient":"one@example.com"}
                                """))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/nodes/" + secondId + "/grants")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipient":"two@example.com"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.detail").value("Too many requests. Try again later."));
    }

    private String createFolder(Cookie session, String parentId, String name) throws Exception {
        return jsonMapper.readTree(mockMvc.perform(post("/api/v1/nodes/" + parentId + "/folders")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s"}
                                """.formatted(name)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString())
                .get("id")
                .asString();
    }

    private Cookie registerAndConfirm(String email, String nickname) throws Exception {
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
        Matcher matcher = TOKEN_PATTERN.matcher(mailClient.lastMessage().textBody());
        assertThat(matcher.find()).isTrue();
        mockMvc.perform(post("/api/v1/auth/confirm-email")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s"}
                                """.formatted(matcher.group(1))))
                .andExpect(status().isNoContent());
        Cookie cookie = result.getResponse().getCookie("cd_session");
        assertThat(cookie).isNotNull();
        return cookie;
    }
}
