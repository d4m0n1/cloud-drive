package com.d4m0n1.clouddrive.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.d4m0n1.clouddrive.MailTestConfiguration;
import com.d4m0n1.clouddrive.TestcontainersConfiguration;
import com.d4m0n1.clouddrive.auth.repository.EmailTokenRepository;
import com.d4m0n1.clouddrive.auth.repository.SessionRepository;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.files.domain.NodeStatus;
import com.d4m0n1.clouddrive.files.repository.NodeRepository;
import com.d4m0n1.clouddrive.files.service.TrashService;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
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
class TrashApiIntegrationTest {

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
    private TrashService trash;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JsonMapper jsonMapper;

    @BeforeEach
    void clearData() {
        tokens.deleteAll();
        sessions.deleteAll();
        nodes.deleteAll();
        users.deleteAll();
    }

    @Test
    void trashRestoreAndHideFromOtherUsers() throws Exception {
        Cookie owner = register("owner@example.com", "Owner", "correct-horse");
        Cookie other = register("other@example.com", "Other", "correct-horse");
        String rootId = readId(mockMvc.perform(get("/api/v1/nodes/root").cookie(owner)).andReturn());
        String docsId = createFolder(owner, rootId, "Docs");
        String notesId = createFolder(owner, docsId, "Notes");

        mockMvc.perform(delete("/api/v1/nodes/" + rootId).with(csrf()).cookie(owner))
                .andExpect(status().isBadRequest());

        mockMvc.perform(delete("/api/v1/nodes/" + notesId).with(csrf()).cookie(owner))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/nodes/" + docsId + "/children").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));

        mockMvc.perform(get("/api/v1/trash").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(notesId))
                .andExpect(jsonPath("$.items[0].name").value("Notes"))
                .andExpect(jsonPath("$.items[0].originalPath").value("Docs"))
                .andExpect(jsonPath("$.items[0].trashedAt").isNotEmpty())
                .andExpect(jsonPath("$.items[0].purgeAt").isNotEmpty());

        mockMvc.perform(get("/api/v1/nodes/" + notesId + "/children").cookie(owner))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/trash/" + notesId + "/restore").with(csrf()).cookie(other))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/trash/" + notesId).with(csrf()).cookie(other))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/trash/" + notesId + "/restore").with(csrf()).cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Notes"))
                .andExpect(jsonPath("$.parentId").value(docsId));

        mockMvc.perform(get("/api/v1/trash").cookie(owner))
                .andExpect(jsonPath("$.items.length()").value(0));
        mockMvc.perform(get("/api/v1/nodes/" + docsId + "/children").cookie(owner))
                .andExpect(jsonPath("$.items[0].id").value(notesId));
    }

    @Test
    void trashedFolderKeepsContentsAndRestoresThemTogether() throws Exception {
        Cookie owner = register("owner@example.com", "Owner", "correct-horse");
        String rootId = readId(mockMvc.perform(get("/api/v1/nodes/root").cookie(owner)).andReturn());
        String parentId = createFolder(owner, rootId, "Parent");
        String childId = createFolder(owner, parentId, "Child");

        mockMvc.perform(delete("/api/v1/nodes/" + parentId).with(csrf()).cookie(owner))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/trash").cookie(owner))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(parentId));
        assertThat(nodes.findById(UUID.fromString(childId)).orElseThrow().getStatus()).isEqualTo(NodeStatus.TRASHED);

        mockMvc.perform(post("/api/v1/trash/" + parentId + "/restore").with(csrf()).cookie(owner))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/nodes/" + parentId + "/children").cookie(owner))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(childId));
    }

    @Test
    void restoreUsesNextNameAndFallsBackToRoot() throws Exception {
        Cookie owner = register("owner@example.com", "Owner", "correct-horse");
        String rootId = readId(mockMvc.perform(get("/api/v1/nodes/root").cookie(owner)).andReturn());
        String docsId = createFolder(owner, rootId, "Docs");
        String notesId = createFolder(owner, docsId, "Notes");

        mockMvc.perform(delete("/api/v1/nodes/" + notesId).with(csrf()).cookie(owner))
                .andExpect(status().isNoContent());
        createFolder(owner, docsId, "Notes");

        mockMvc.perform(post("/api/v1/trash/" + notesId + "/restore").with(csrf()).cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Notes (1)"))
                .andExpect(jsonPath("$.parentId").value(docsId));

        String extraId = createFolder(owner, docsId, "Extra");
        mockMvc.perform(delete("/api/v1/nodes/" + extraId).with(csrf()).cookie(owner))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/nodes/" + docsId).with(csrf()).cookie(owner))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/trash/" + docsId).with(csrf()).cookie(owner))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/trash/" + extraId + "/restore").with(csrf()).cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Extra"))
                .andExpect(jsonPath("$.parentId").value(rootId));
    }

    @Test
    void emptyTrashRemovesEveryObject() throws Exception {
        Cookie owner = register("owner@example.com", "Owner", "correct-horse");
        String rootId = readId(mockMvc.perform(get("/api/v1/nodes/root").cookie(owner)).andReturn());
        String firstId = createFolder(owner, rootId, "First");
        String secondId = createFolder(owner, rootId, "Second");

        mockMvc.perform(delete("/api/v1/nodes/" + firstId).with(csrf()).cookie(owner))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/nodes/" + secondId).with(csrf()).cookie(owner))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/v1/trash").with(csrf()).cookie(owner))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/trash").cookie(owner))
                .andExpect(jsonPath("$.items.length()").value(0));
        assertThat(nodes.findById(UUID.fromString(firstId))).isEmpty();
        assertThat(nodes.findById(UUID.fromString(secondId))).isEmpty();
    }

    @Test
    void purgeExpiredDeletesOnlyOldTrash() throws Exception {
        Cookie owner = register("owner@example.com", "Owner", "correct-horse");
        String rootId = readId(mockMvc.perform(get("/api/v1/nodes/root").cookie(owner)).andReturn());
        String oldId = createFolder(owner, rootId, "Old");
        String freshId = createFolder(owner, rootId, "Fresh");

        mockMvc.perform(delete("/api/v1/nodes/" + oldId).with(csrf()).cookie(owner))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/nodes/" + freshId).with(csrf()).cookie(owner))
                .andExpect(status().isNoContent());

        entityManager.createQuery("update Node n set n.trashedAt = :trashedAt where n.id = :id")
                .setParameter("trashedAt", Instant.now().minus(Duration.ofDays(8)))
                .setParameter("id", UUID.fromString(oldId))
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        assertThat(trash.purgeExpired(Instant.now())).isEqualTo(1);
        assertThat(nodes.findById(UUID.fromString(oldId))).isEmpty();
        assertThat(nodes.findById(UUID.fromString(freshId))).isPresent();
    }

    private String createFolder(Cookie session, String parentId, String name) throws Exception {
        return readId(mockMvc.perform(post("/api/v1/nodes/" + parentId + "/folders")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s"}
                                """.formatted(name)))
                .andExpect(status().isCreated())
                .andReturn());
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

    private String readId(MvcResult result) throws Exception {
        JsonNode tree = jsonMapper.readTree(result.getResponse().getContentAsString());
        return tree.get("id").asString();
    }
}
