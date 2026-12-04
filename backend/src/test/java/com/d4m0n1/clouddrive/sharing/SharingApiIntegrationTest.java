package com.d4m0n1.clouddrive.sharing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.d4m0n1.clouddrive.MailTestConfiguration;
import com.d4m0n1.clouddrive.MailTestConfiguration.RecordingMailClient;
import com.d4m0n1.clouddrive.TestcontainersConfiguration;
import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.EmailTokenRepository;
import com.d4m0n1.clouddrive.auth.repository.SessionRepository;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.files.repository.NodeRepository;
import com.d4m0n1.clouddrive.sharing.repository.AccessGrantRepository;
import com.d4m0n1.clouddrive.sharing.repository.PublicLinkRepository;
import com.d4m0n1.clouddrive.sharing.service.SharingService;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.time.Instant;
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
import tools.jackson.databind.json.JsonMapper;

@Import({TestcontainersConfiguration.class, MailTestConfiguration.class})
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SharingApiIntegrationTest {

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
    private PublicLinkRepository links;

    @Autowired
    private AccessGrantRepository grants;

    @Autowired
    private SharingService sharing;

    @Autowired
    private RecordingMailClient mailClient;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JsonMapper jsonMapper;

    @BeforeEach
    void clearData() {
        tokens.deleteAll();
        sessions.deleteAll();
        links.deleteAll();
        grants.deleteAll();
        nodes.deleteAll();
        users.deleteAll();
        mailClient.clear();
    }

    @Test
    void publicLinkIsRevokedByTrashAndReplacedAfterDisable() throws Exception {
        Cookie owner = registerAndConfirm("owner@example.com", "Owner");
        Cookie other = registerAndConfirm("other@example.com", "Other");
        String rootId = rootId(owner);
        String folderId = createFolder(owner, rootId, "Docs");
        String childId = createFolder(owner, folderId, "Notes");

        MvcResult created = mockMvc.perform(post("/api/v1/nodes/" + folderId + "/link").with(csrf()).cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodeId").value(folderId))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.url").value(org.hamcrest.Matchers.containsString("/s/")))
                .andReturn();
        String token = jsonMapper.readTree(created.getResponse().getContentAsString()).get("token").asString();

        mockMvc.perform(post("/api/v1/nodes/" + folderId + "/link").with(csrf()).cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value(token));
        mockMvc.perform(post("/api/v1/nodes/" + folderId + "/link").with(csrf()).cookie(other))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/s/" + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(folderId))
                .andExpect(jsonPath("$.name").value("Docs"));
        mockMvc.perform(get("/api/v1/s/" + token + "/nodes/" + childId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Notes"));
        mockMvc.perform(get("/api/v1/s/" + token + "/nodes/" + rootId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Link unavailable"));

        mockMvc.perform(get("/api/v1/nodes/" + rootId + "/children").cookie(owner))
                .andExpect(jsonPath("$.items[?(@.id == '" + folderId + "')].shared").value(true));

        mockMvc.perform(delete("/api/v1/nodes/" + folderId).with(csrf()).cookie(owner))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/s/" + token))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/trash/" + folderId + "/restore").with(csrf()).cookie(owner))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/s/" + token))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/nodes/" + folderId + "/link").with(csrf()).cookie(owner))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/s/" + token))
                .andExpect(status().isNotFound());

        String replacement = jsonMapper.readTree(mockMvc.perform(post("/api/v1/nodes/" + folderId + "/link")
                        .with(csrf())
                        .cookie(owner))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString())
                .get("token")
                .asString();
        assertThat(replacement).isNotEqualTo(token);

        mockMvc.perform(delete("/api/v1/nodes/" + folderId).with(csrf()).cookie(owner))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/trash/" + folderId).with(csrf()).cookie(owner))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/s/" + replacement))
                .andExpect(status().isNotFound());
        entityManager.flush();
        entityManager.clear();
        assertThat(links.count()).isZero();
        assertThat(grants.count()).isZero();
    }

    @Test
    void grantsAccessByNicknameAndHidesNestedShares() throws Exception {
        Cookie owner = registerAndConfirm("owner@example.com", "Owner");
        Cookie recipient = registerAndConfirm("recipient@example.com", "Recipient");
        String rootId = rootId(owner);
        String parentId = createFolder(owner, rootId, "Parent");
        String childId = createFolder(owner, parentId, "Child");
        String outsideId = createFolder(owner, rootId, "Outside");

        mockMvc.perform(post("/api/v1/nodes/" + parentId + "/grants")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipient":"Recipient"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recipient").value("Recipient"));
        String childGrantId = jsonMapper.readTree(mockMvc.perform(post("/api/v1/nodes/" + childId + "/grants")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipient":"recipient"}
                                """))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString())
                .get("id")
                .asString();

        mockMvc.perform(get("/api/v1/shared").cookie(recipient))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(parentId))
                .andExpect(jsonPath("$.items[0].ownerNickname").value("Owner"));
        mockMvc.perform(get("/api/v1/shared/nodes/" + childId + "/children").cookie(recipient))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/shared/nodes/" + outsideId).cookie(recipient))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/nodes/" + childId)
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"parentId":"%s"}
                                """.formatted(rootId)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/shared").cookie(recipient))
                .andExpect(jsonPath("$.items.length()").value(2));

        mockMvc.perform(delete("/api/v1/nodes/" + parentId + "/grants/" + parentGrantId(owner, parentId))
                        .with(csrf())
                        .cookie(owner))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/shared/" + childId).with(csrf()).cookie(recipient))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/shared").cookie(recipient))
                .andExpect(jsonPath("$.items.length()").value(0));
        assertThat(childGrantId).isNotBlank();

        mockMvc.perform(post("/api/v1/nodes/" + parentId + "/grants")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipient":"Owner"}
                                """))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/nodes/" + parentId + "/grants")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipient":"missing"}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void emailGrantLooksTheSameUntilTheAddressIsConfirmed() throws Exception {
        Cookie owner = registerAndConfirm("owner@example.com", "Owner");
        String folderId = createFolder(owner, rootId(owner), "Docs");
        mailClient.clear();

        mockMvc.perform(post("/api/v1/nodes/" + folderId + "/grants")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipient":"New.User@Example.com"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recipient").value("new.user@example.com"));
        assertThat(mailClient.lastMessage().to()).isEqualTo("new.user@example.com");
        assertThat(mailClient.lastMessage().textBody()).contains("/register");

        Cookie known = registerAndConfirm("known@example.com", "Known");
        mailClient.clear();
        mockMvc.perform(post("/api/v1/nodes/" + folderId + "/grants")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipient":"known@example.com"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recipient").value("known@example.com"));
        assertThat(mailClient.lastMessage().textBody()).contains("/shared");
        mockMvc.perform(get("/api/v1/shared").cookie(known))
                .andExpect(jsonPath("$.items.length()").value(1));

        Cookie invited = register("new.user@example.com", "NewUser", "correct-horse");
        mockMvc.perform(get("/api/v1/shared").cookie(invited))
                .andExpect(status().isForbidden());
        confirmLatestEmail();
        mockMvc.perform(get("/api/v1/shared").cookie(invited))
                .andExpect(jsonPath("$.items[0].id").value(folderId));

        mockMvc.perform(get("/api/v1/sharing").cookie(owner))
                .andExpect(jsonPath("$.grants.length()").value(2));
    }

    @Test
    void unconfirmedUserCannotShareAndBlockedOwnerSuspendsAccess() throws Exception {
        Cookie owner = register("owner@example.com", "Owner", "correct-horse");
        String folderId = createFolder(owner, rootId(owner), "Docs");
        mockMvc.perform(post("/api/v1/nodes/" + folderId + "/link").with(csrf()).cookie(owner))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Confirm your email to share"));

        confirmLatestEmail();
        String token = jsonMapper.readTree(mockMvc.perform(post("/api/v1/nodes/" + folderId + "/link")
                        .with(csrf())
                        .cookie(owner))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString())
                .get("token")
                .asString();
        Cookie recipient = registerAndConfirm("recipient@example.com", "Recipient");
        mockMvc.perform(post("/api/v1/nodes/" + folderId + "/grants")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipient":"Recipient"}
                                """))
                .andExpect(status().isCreated());

        User user = users.findByEmail("owner@example.com").orElseThrow();
        user.block(Instant.now().plus(Duration.ofDays(1)), "spam", Instant.now());
        users.saveAndFlush(user);

        mockMvc.perform(get("/api/v1/s/" + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Link unavailable"));
        mockMvc.perform(get("/api/v1/shared").cookie(recipient))
                .andExpect(jsonPath("$.items.length()").value(0));
        mockMvc.perform(get("/api/v1/auth/me").cookie(owner))
                .andExpect(status().isUnauthorized());
        assertThat(sessions.findByUserIdOrderByLastSeenAtDesc(user.getId())).isEmpty();
    }

    @Test
    void expiredEmailGrantIsRemoved() throws Exception {
        Cookie owner = registerAndConfirm("owner@example.com", "Owner");
        String folderId = createFolder(owner, rootId(owner), "Docs");
        mockMvc.perform(post("/api/v1/nodes/" + folderId + "/grants")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipient":"later@example.com"}
                                """))
                .andExpect(status().isCreated());

        entityManager.createQuery("update AccessGrant g set g.expiresAt = :expiresAt")
                .setParameter("expiresAt", Instant.now().minus(Duration.ofDays(1)))
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        assertThat(sharing.purgeExpired(Instant.now())).isEqualTo(1);
        assertThat(grants.count()).isZero();
    }

    private String parentGrantId(Cookie owner, String parentId) throws Exception {
        return jsonMapper.readTree(mockMvc.perform(get("/api/v1/nodes/" + parentId + "/grants").cookie(owner))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString())
                .get(0)
                .get("id")
                .asString();
    }

    private String rootId(Cookie session) throws Exception {
        return jsonMapper.readTree(mockMvc.perform(get("/api/v1/nodes/root").cookie(session))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString())
                .get("id")
                .asString();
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
        Cookie cookie = register(email, nickname, "correct-horse");
        confirmLatestEmail();
        return cookie;
    }

    private Cookie register(String email, String nickname, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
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
        Cookie cookie = result.getResponse().getCookie("cd_session");
        assertThat(cookie).isNotNull();
        return cookie;
    }

    private void confirmLatestEmail() throws Exception {
        Matcher matcher = TOKEN_PATTERN.matcher(mailClient.lastMessage().textBody());
        assertThat(matcher.find()).isTrue();
        mockMvc.perform(post("/api/v1/auth/confirm-email")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s"}
                                """.formatted(matcher.group(1))))
                .andExpect(status().isNoContent());
    }
}
