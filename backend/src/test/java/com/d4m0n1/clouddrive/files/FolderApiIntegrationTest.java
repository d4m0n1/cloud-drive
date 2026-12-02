package com.d4m0n1.clouddrive.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.d4m0n1.clouddrive.MailTestConfiguration;
import com.d4m0n1.clouddrive.TestcontainersConfiguration;
import com.d4m0n1.clouddrive.auth.repository.EmailTokenRepository;
import com.d4m0n1.clouddrive.auth.repository.SessionRepository;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.files.repository.NodeRepository;
import jakarta.servlet.http.Cookie;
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
class FolderApiIntegrationTest {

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
    private JsonMapper jsonMapper;

    @BeforeEach
    void clearData() {
        tokens.deleteAll();
        sessions.deleteAll();
        nodes.deleteAll();
        users.deleteAll();
    }

    @Test
    void createsListsRenamesAndMovesFolders() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse");

        String rootId = jsonMapper.readTree(mockMvc.perform(get("/api/v1/nodes/root").cookie(session))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.type").value("FOLDER"))
                        .andExpect(jsonPath("$.name").value(""))
                        .andReturn()
                        .getResponse()
                        .getContentAsString())
                .get("id")
                .asString();

        String docsId = jsonMapper.readTree(mockMvc.perform(post("/api/v1/nodes/" + rootId + "/folders")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Docs"}
                                """))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.name").value("Docs"))
                        .andExpect(jsonPath("$.parentId").value(rootId))
                        .andReturn()
                        .getResponse()
                        .getContentAsString())
                .get("id")
                .asString();

        mockMvc.perform(post("/api/v1/nodes/" + rootId + "/folders")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"docs"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("docs (1)"));

        mockMvc.perform(get("/api/v1/nodes/" + rootId + "/children").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2));

        mockMvc.perform(patch("/api/v1/nodes/" + docsId)
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Documents"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Documents"));

        String archiveId = jsonMapper.readTree(mockMvc.perform(post("/api/v1/nodes/" + rootId + "/folders")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Archive"}
                                """))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString())
                .get("id")
                .asString();

        mockMvc.perform(patch("/api/v1/nodes/" + docsId)
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"parentId":"%s"}
                                """.formatted(archiveId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentId").value(archiveId))
                .andExpect(jsonPath("$.name").value("Documents"));

        mockMvc.perform(get("/api/v1/nodes/" + archiveId + "/children").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Documents"));
    }

    @Test
    void rejectsMoveIntoOwnSubtreeAndHidesOtherUsersNodes() throws Exception {
        Cookie owner = register("owner@example.com", "Owner", "correct-horse");
        Cookie other = register("other@example.com", "Other", "correct-horse");

        String rootId = readId(mockMvc.perform(get("/api/v1/nodes/root").cookie(owner))
                .andExpect(status().isOk())
                .andReturn());

        String parentId = readId(mockMvc.perform(post("/api/v1/nodes/" + rootId + "/folders")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Parent"}
                                """))
                .andExpect(status().isCreated())
                .andReturn());

        String childId = readId(mockMvc.perform(post("/api/v1/nodes/" + parentId + "/folders")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Child"}
                                """))
                .andExpect(status().isCreated())
                .andReturn());

        mockMvc.perform(patch("/api/v1/nodes/" + parentId)
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"parentId":"%s"}
                                """.formatted(childId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/nodes/" + parentId + "/children").cookie(other))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("This object no longer exists"));

        mockMvc.perform(get("/api/v1/nodes/" + UUID.randomUUID() + "/children").cookie(owner))
                .andExpect(status().isNotFound());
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
