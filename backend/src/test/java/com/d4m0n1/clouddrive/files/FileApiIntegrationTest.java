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
import com.d4m0n1.clouddrive.files.repository.NodeRepository;
import com.d4m0n1.clouddrive.files.repository.StorageDeletionRepository;
import com.d4m0n1.clouddrive.files.repository.UploadRepository;
import com.d4m0n1.clouddrive.files.service.StorageDeletionProcessor;
import jakarta.servlet.http.Cookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Import({TestcontainersConfiguration.class, MailTestConfiguration.class})
@SpringBootTest(properties = {
        "cloud-drive.storage.enabled=true",
        "cloud-drive.storage.create-bucket=true",
        "cloud-drive.storage.path-style-access=true",
        "cloud-drive.storage.region=us-east-1",
        "cloud-drive.storage.bucket=cloud-drive",
        "cloud-drive.storage.access-key=cloud_drive_access_key",
        "cloud-drive.storage.secret-key=cloud_drive_secret_key_local_only",
        "cloud-drive.cleanup.enabled=false"
})
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class FileApiIntegrationTest {

    private static final int SEAWEED_S3_PORT = 8333;

    @Container
    @SuppressWarnings("resource")
    static final GenericContainer<?> seaweedFs = new GenericContainer<>(
                    DockerImageName.parse("chrislusf/seaweedfs:4.56"))
            .withCommand(
                    "server",
                    "-s3",
                    "-s3.config=/etc/seaweedfs/s3.json",
                    "-dir=/data",
                    "-ip.bind=0.0.0.0")
            .withExposedPorts(SEAWEED_S3_PORT)
            .withCopyFileToContainer(
                    MountableFile.forClasspathResource("seaweedfs-s3.json"),
                    "/etc/seaweedfs/s3.json")
            .waitingFor(Wait.forLogMessage(".*Start Seaweed S3 API Server.*", 1)
                    .withStartupTimeout(Duration.ofMinutes(2)));

    @DynamicPropertySource
    static void registerStorageEndpoint(DynamicPropertyRegistry registry) {
        registry.add(
                "cloud-drive.storage.endpoint",
                () -> "http://" + seaweedFs.getHost() + ":" + seaweedFs.getMappedPort(SEAWEED_S3_PORT));
    }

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

    @Autowired
    private StorageDeletionRepository deletions;

    @Autowired
    private StorageDeletionProcessor deletionProcessor;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @BeforeEach
    void clearData() {
        tokens.deleteAll();
        sessions.deleteAll();
        deletions.deleteAll();
        uploads.deleteAll();
        nodes.deleteAll();
        users.deleteAll();
    }

    @Test
    void uploadsDownloadsAndDeletesFileWithQuota() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse");
        String rootId = readId(mockMvc.perform(get("/api/v1/nodes/root").cookie(session))
                .andExpect(status().isOk())
                .andReturn());

        byte[] payload = "hello-cloud-drive".getBytes(StandardCharsets.UTF_8);

        JsonNode initiated = jsonMapper.readTree(mockMvc.perform(post("/api/v1/uploads")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "parentId": "%s",
                                  "name": "notes.txt",
                                  "sizeBytes": %d,
                                  "contentType": "text/plain"
                                }
                                """.formatted(rootId, payload.length)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.uploadId").isNotEmpty())
                .andExpect(jsonPath("$.uploadUrl").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString());

        String uploadId = initiated.get("uploadId").asString();
        URI uploadUrl = URI.create(initiated.get("uploadUrl").asString());

        HttpResponse<Void> putResponse = httpClient.send(
                HttpRequest.newBuilder(uploadUrl)
                        .timeout(Duration.ofSeconds(30))
                        .header("Content-Type", "text/plain")
                        .PUT(HttpRequest.BodyPublishers.ofByteArray(payload))
                        .build(),
                HttpResponse.BodyHandlers.discarding());
        assertThat(putResponse.statusCode()).isBetween(200, 299);

        String fileId = readId(mockMvc.perform(post("/api/v1/uploads/" + uploadId + "/complete")
                        .with(csrf())
                        .cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("FILE"))
                .andExpect(jsonPath("$.name").value("notes.txt"))
                .andExpect(jsonPath("$.sizeBytes").value(payload.length))
                .andReturn());

        mockMvc.perform(get("/api/v1/quota").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usedBytes").value(payload.length))
                .andExpect(jsonPath("$.reservedBytes").value(0))
                .andExpect(jsonPath("$.totalBytes").value(500_000_000));

        assertThat(users.findAll().getFirst().getUsedBytes()).isEqualTo(payload.length);

        JsonNode download = jsonMapper.readTree(mockMvc.perform(get("/api/v1/nodes/" + fileId + "/download")
                        .cookie(session))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());

        HttpResponse<byte[]> getResponse = httpClient.send(
                HttpRequest.newBuilder(URI.create(download.get("downloadUrl").asString()))
                        .timeout(Duration.ofSeconds(30))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertThat(getResponse.statusCode()).isEqualTo(200);
        assertThat(getResponse.body()).isEqualTo(payload);

        mockMvc.perform(delete("/api/v1/nodes/" + fileId)
                        .with(csrf())
                        .cookie(session))
                .andExpect(status().isNoContent());

        assertThat(users.findAll().getFirst().getUsedBytes()).isEqualTo(payload.length);
        assertThat(deletions.findAll()).isEmpty();
        mockMvc.perform(get("/api/v1/nodes/" + fileId + "/download").cookie(session))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/trash").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("notes.txt"));

        mockMvc.perform(delete("/api/v1/trash/" + fileId)
                        .with(csrf())
                        .cookie(session))
                .andExpect(status().isNoContent());

        assertThat(users.findAll().getFirst().getUsedBytes()).isZero();
        assertThat(deletions.findAll()).hasSize(1);

        int processed = deletionProcessor.processDue(Instant.now());
        assertThat(processed).isEqualTo(1);
        assertThat(deletions.findAll()).isEmpty();
    }

    @Test
    void abortsUploadAndRejectsOversizedDeclare() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse");
        String rootId = readId(mockMvc.perform(get("/api/v1/nodes/root").cookie(session))
                .andExpect(status().isOk())
                .andReturn());

        mockMvc.perform(post("/api/v1/uploads")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "parentId": "%s",
                                  "name": "big.bin",
                                  "sizeBytes": 500000001,
                                  "contentType": "application/octet-stream"
                                }
                                """.formatted(rootId)))
                .andExpect(status().isContentTooLarge());

        String uploadId = jsonMapper.readTree(mockMvc.perform(post("/api/v1/uploads")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "parentId": "%s",
                                  "name": "temp.txt",
                                  "sizeBytes": 4,
                                  "contentType": "text/plain"
                                }
                                """.formatted(rootId)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString())
                .get("uploadId")
                .asString();

        mockMvc.perform(get("/api/v1/quota").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservedBytes").value(4));

        mockMvc.perform(delete("/api/v1/uploads/" + uploadId)
                        .with(csrf())
                        .cookie(session))
                .andExpect(status().isNoContent());

        assertThat(uploads.findAll()).isEmpty();
        assertThat(deletions.findAll()).hasSize(1);
        mockMvc.perform(get("/api/v1/quota").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservedBytes").value(0));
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
