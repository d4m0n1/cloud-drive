package com.d4m0n1.clouddrive.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.d4m0n1.clouddrive.MailTestConfiguration;
import com.d4m0n1.clouddrive.TestcontainersConfiguration;
import com.d4m0n1.clouddrive.auth.repository.EmailTokenRepository;
import com.d4m0n1.clouddrive.auth.repository.SessionRepository;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.common.Ids;
import com.d4m0n1.clouddrive.files.domain.Upload;
import com.d4m0n1.clouddrive.files.repository.NodeRepository;
import com.d4m0n1.clouddrive.files.repository.UploadRepository;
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
import tools.jackson.databind.json.JsonMapper;

@Import({TestcontainersConfiguration.class, MailTestConfiguration.class})
@SpringBootTest(properties = {
        "cloud-drive.files.max-nesting-depth=2",
        "cloud-drive.files.max-objects-per-folder=2",
        "cloud-drive.files.max-concurrent-uploads=1",
        "cloud-drive.files.service-storage-limit-bytes=10"
})
@AutoConfigureMockMvc
@Transactional
class FileLimitIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private UserRepository users;

    @Autowired
    private SessionRepository sessions;

    @Autowired
    private EmailTokenRepository tokens;

    @Autowired
    private NodeRepository nodes;

    @Autowired
    private UploadRepository uploads;

    @BeforeEach
    void clearData() {
        tokens.deleteAll();
        sessions.deleteAll();
        uploads.deleteAll();
        nodes.deleteAll();
        users.deleteAll();
    }

    @Test
    void rejectsFolderPastNestingDepth() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse");
        String rootId = rootId(session);
        String firstId = createFolder(session, rootId, "First");
        String secondId = createFolder(session, firstId, "Second");

        mockMvc.perform(post("/api/v1/nodes/" + secondId + "/folders")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Third"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Folder nesting limit reached"));
    }

    @Test
    void rejectsObjectPastFolderLimit() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse");
        String rootId = rootId(session);
        createFolder(session, rootId, "Docs");
        createFolder(session, rootId, "Photos");

        mockMvc.perform(post("/api/v1/nodes/" + rootId + "/folders")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Music"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Folder limit reached"));
    }

    @Test
    void rejectsUploadPastConcurrentLimit() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse");
        String rootId = rootId(session);
        Instant now = Instant.now();
        uploads.saveAndFlush(new Upload(
                Ids.uuidV7(),
                users.findByEmail("damir@example.com").orElseThrow().getId(),
                UUID.fromString(rootId),
                "pending.txt",
                1L,
                "text/plain",
                Ids.uuidV7().toString(),
                now.plus(Duration.ofHours(1)),
                now));

        mockMvc.perform(post("/api/v1/uploads")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "parentId": "%s",
                                  "name": "another.txt",
                                  "sizeBytes": 1,
                                  "contentType": "text/plain"
                                }
                                """.formatted(rootId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Too many concurrent uploads"));
    }

    @Test
    void rejectsUploadPastServiceStorageLimit() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse");
        String rootId = rootId(session);

        mockMvc.perform(post("/api/v1/uploads")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "parentId": "%s",
                                  "name": "notes.txt",
                                  "sizeBytes": 11,
                                  "contentType": "text/plain"
                                }
                                """.formatted(rootId)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("The service is temporarily not accepting new files"));
        assertThat(uploads.count()).isZero();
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
}
