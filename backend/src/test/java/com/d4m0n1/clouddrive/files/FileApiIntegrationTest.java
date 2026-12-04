package com.d4m0n1.clouddrive.files;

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
import com.d4m0n1.clouddrive.auth.repository.EmailTokenRepository;
import com.d4m0n1.clouddrive.auth.repository.SessionRepository;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.common.storage.StorageProperties;
import com.d4m0n1.clouddrive.files.repository.NodeRepository;
import com.d4m0n1.clouddrive.files.repository.StorageDeletionRepository;
import com.d4m0n1.clouddrive.files.repository.UploadRepository;
import com.d4m0n1.clouddrive.files.service.StorageDeletionProcessor;
import com.d4m0n1.clouddrive.files.service.UploadService;
import com.d4m0n1.clouddrive.sharing.repository.AccessGrantRepository;
import com.d4m0n1.clouddrive.sharing.repository.PublicLinkRepository;
import jakarta.servlet.http.Cookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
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

    @Autowired
    private UploadService uploadService;

    @Autowired
    private S3Client s3Client;

    @Autowired
    private StorageProperties storageProperties;

    private static final Pattern TOKEN_PATTERN = Pattern.compile("/confirm#token=([A-Za-z0-9_-]+)");

    @Autowired
    private PublicLinkRepository links;

    @Autowired
    private AccessGrantRepository grants;

    @Autowired
    private RecordingMailClient mailClient;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @BeforeEach
    void clearData() {
        tokens.deleteAll();
        sessions.deleteAll();
        deletions.deleteAll();
        uploads.deleteAll();
        links.deleteAll();
        grants.deleteAll();
        nodes.deleteAll();
        users.deleteAll();
        mailClient.clear();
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

    @Test
    void rejectsCompletionWhenUploadedSizeDiffers() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse");
        String rootId = rootId(session);
        byte[] payload = "hello-cloud-drive".getBytes(StandardCharsets.UTF_8);
        JsonNode initiated = initiateUpload(session, rootId, "notes.txt", payload.length);
        putBytes(initiated.get("uploadUrl").asString(), payload);

        String storageKey = uploads.findById(UUID.fromString(initiated.get("uploadId").asString()))
                .orElseThrow()
                .getStorageKey();
        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(storageProperties.bucket())
                        .key(storageKey)
                        .contentType("text/plain")
                        .build(),
                RequestBody.fromString("x"));

        mockMvc.perform(post("/api/v1/uploads/" + initiated.get("uploadId").asString() + "/complete")
                        .with(csrf())
                        .cookie(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Uploaded file size does not match"));

        assertThat(uploads.findAll()).isEmpty();
        assertThat(deletions.findAll()).hasSize(1);
        mockMvc.perform(get("/api/v1/quota").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservedBytes").value(0))
                .andExpect(jsonPath("$.usedBytes").value(0));
    }

    @Test
    void rejectsCompletionWhenTargetFolderIsGone() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse");
        String rootId = rootId(session);
        String folderId = readId(mockMvc.perform(post("/api/v1/nodes/" + rootId + "/folders")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Docs"}
                                """))
                .andExpect(status().isCreated())
                .andReturn());

        byte[] payload = "notes".getBytes(StandardCharsets.UTF_8);
        JsonNode initiated = initiateUpload(session, folderId, "notes.txt", payload.length);
        putBytes(initiated.get("uploadUrl").asString(), payload);

        mockMvc.perform(delete("/api/v1/nodes/" + folderId).with(csrf()).cookie(session))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/uploads/" + initiated.get("uploadId").asString() + "/complete")
                        .with(csrf())
                        .cookie(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Target folder is no longer available"));

        assertThat(uploads.findAll()).isEmpty();
        assertThat(deletions.findAll()).hasSize(1);
        mockMvc.perform(get("/api/v1/quota").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservedBytes").value(0));
    }

    @Test
    void expiredUploadReleasesReservation() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse");
        initiateUpload(session, rootId(session), "pending.txt", 4);

        mockMvc.perform(get("/api/v1/quota").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservedBytes").value(4));

        uploadService.cleanupExpired(Instant.now().plus(Duration.ofDays(2)));
        assertThat(uploads.findAll()).isEmpty();
        assertThat(deletions.findAll()).hasSize(1);
        mockMvc.perform(get("/api/v1/quota").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservedBytes").value(0));
    }

    @Test
    void secondUploadCannotExceedQuotaWhileFirstIsReserved() throws Exception {
        Cookie session = register("damir@example.com", "Damir", "correct-horse");
        String rootId = rootId(session);
        long reserved = 400_000_000L;

        initiateUpload(session, rootId, "first.bin", reserved);

        mockMvc.perform(post("/api/v1/uploads")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "parentId": "%s",
                                  "name": "second.bin",
                                  "sizeBytes": 200000000,
                                  "contentType": "application/octet-stream"
                                }
                                """.formatted(rootId)))
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.detail").value("Not enough free space"));

        assertThat(uploads.findAll()).hasSize(1);
        mockMvc.perform(get("/api/v1/quota").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservedBytes").value(reserved))
                .andExpect(jsonPath("$.usedBytes").value(0));
    }

    @Test
    void granteeCanDownloadSharedFileAndStrangerCannot() throws Exception {
        Cookie owner = register("owner@example.com", "Owner", "correct-horse");
        confirmLatestEmail();
        Cookie grantee = register("grantee@example.com", "Grantee", "correct-horse");
        confirmLatestEmail();
        Cookie stranger = register("stranger@example.com", "Stranger", "correct-horse");
        confirmLatestEmail();

        String rootId = readId(mockMvc.perform(get("/api/v1/nodes/root").cookie(owner))
                .andExpect(status().isOk())
                .andReturn());
        byte[] payload = "shared".getBytes(StandardCharsets.UTF_8);
        JsonNode initiated = jsonMapper.readTree(mockMvc.perform(post("/api/v1/uploads")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "parentId": "%s",
                                  "name": "shared.txt",
                                  "sizeBytes": %d,
                                  "contentType": "text/plain"
                                }
                                """.formatted(rootId, payload.length)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());

        httpClient.send(
                HttpRequest.newBuilder(URI.create(initiated.get("uploadUrl").asString()))
                        .timeout(Duration.ofSeconds(30))
                        .header("Content-Type", "text/plain")
                        .PUT(HttpRequest.BodyPublishers.ofByteArray(payload))
                        .build(),
                HttpResponse.BodyHandlers.discarding());

        String fileId = readId(mockMvc.perform(post("/api/v1/uploads/" + initiated.get("uploadId").asString() + "/complete")
                        .with(csrf())
                        .cookie(owner))
                .andExpect(status().isOk())
                .andReturn());

        mockMvc.perform(post("/api/v1/nodes/" + fileId + "/grants")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipient":"Grantee"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/shared/nodes/" + fileId + "/download").cookie(stranger))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/nodes/" + fileId + "/download").cookie(stranger))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("This object no longer exists"));
        mockMvc.perform(patch("/api/v1/nodes/" + fileId)
                        .with(csrf())
                        .cookie(grantee)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"stolen.txt"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("This object no longer exists"));
        mockMvc.perform(delete("/api/v1/nodes/" + fileId).with(csrf()).cookie(grantee))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("This object no longer exists"));
        assertThat(nodes.findById(UUID.fromString(fileId))).isPresent();

        JsonNode download = jsonMapper.readTree(mockMvc.perform(get("/api/v1/shared/nodes/" + fileId + "/download")
                        .cookie(grantee))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());
        HttpResponse<byte[]> body = httpClient.send(
                HttpRequest.newBuilder(URI.create(download.get("downloadUrl").asString()))
                        .timeout(Duration.ofSeconds(30))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertThat(body.statusCode()).isEqualTo(200);
        assertThat(body.body()).isEqualTo(payload);
        assertThat(users.findAll().stream()
                .filter(user -> user.getEmail().equals("grantee@example.com"))
                .findFirst()
                .orElseThrow()
                .getUsedBytes()).isZero();
    }

    @Test
    void previewsSafeFilesAndRefusesUnsafeOnes() throws Exception {
        Cookie owner = register("owner@example.com", "Owner", "correct-horse");
        confirmLatestEmail();
        Cookie grantee = register("grantee@example.com", "Grantee", "correct-horse");
        confirmLatestEmail();
        Cookie stranger = register("stranger@example.com", "Stranger", "correct-horse");
        confirmLatestEmail();

        String rootId = readId(mockMvc.perform(get("/api/v1/nodes/root").cookie(owner))
                .andExpect(status().isOk())
                .andReturn());
        byte[] markdown = "# Notes".getBytes(StandardCharsets.UTF_8);
        String fileId = uploadFile(owner, rootId, "notes.md", "text/markdown", markdown);

        HttpResponse<byte[]> preview = fetchPreview(mockMvc.perform(get("/api/v1/nodes/" + fileId + "/preview")
                        .cookie(owner))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(preview.body()).isEqualTo(markdown);
        assertThat(header(preview, "Content-Disposition")).contains("inline").contains("notes.md");
        assertThat(header(preview, "Content-Type")).contains("text/plain").doesNotContain("html");

        HttpResponse<byte[]> download = fetchDownload(mockMvc.perform(get("/api/v1/nodes/" + fileId + "/download")
                        .cookie(owner))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(header(download, "Content-Disposition")).contains("attachment").doesNotContain("inline");

        byte[] jpeg = new byte[] {1, 2, 3};
        String photoId = uploadFile(owner, rootId, "photo.jpg", "image/jpeg", jpeg);
        HttpResponse<byte[]> photo = fetchPreview(mockMvc.perform(get("/api/v1/nodes/" + photoId + "/preview")
                        .cookie(owner))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(header(photo, "Content-Type")).contains("image/jpeg");
        assertThat(header(photo, "Content-Disposition")).contains("inline");

        String htmlId = uploadFile(owner, rootId, "page.html", "text/html", "<p>x</p>".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(get("/api/v1/nodes/" + htmlId + "/preview").cookie(owner))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("This file cannot be previewed"));
        mockMvc.perform(get("/api/v1/nodes/" + htmlId + "/download").cookie(owner))
                .andExpect(status().isOk());

        String svgId = uploadFile(owner, rootId, "diagram.svg", "image/svg+xml", "<svg/>".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(get("/api/v1/nodes/" + svgId + "/preview").cookie(owner))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("This file cannot be previewed"));

        String folderId = readId(mockMvc.perform(post("/api/v1/nodes/" + rootId + "/folders")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Docs"}
                                """))
                .andExpect(status().isCreated())
                .andReturn());
        mockMvc.perform(get("/api/v1/nodes/" + folderId + "/preview").cookie(owner))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Only files can be previewed"));

        mockMvc.perform(post("/api/v1/nodes/" + fileId + "/grants")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipient":"Grantee"}
                                """))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/shared/nodes/" + fileId + "/preview").cookie(stranger))
                .andExpect(status().isNotFound());
        HttpResponse<byte[]> shared = fetchPreview(mockMvc.perform(get("/api/v1/shared/nodes/" + fileId + "/preview")
                        .cookie(grantee))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(shared.body()).isEqualTo(markdown);

        String token = jsonMapper.readTree(mockMvc.perform(post("/api/v1/nodes/" + fileId + "/link")
                        .with(csrf())
                        .cookie(owner))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString())
                .get("token")
                .asString();
        HttpResponse<byte[]> publicPreview = fetchPreview(mockMvc.perform(get("/api/v1/s/" + token + "/nodes/" + fileId + "/preview"))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(publicPreview.body()).isEqualTo(markdown);

        mockMvc.perform(delete("/api/v1/nodes/" + fileId).with(csrf()).cookie(owner))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/nodes/" + fileId + "/preview").cookie(owner))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/s/" + token + "/nodes/" + fileId + "/preview"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Link unavailable"));
    }

    private String uploadFile(Cookie session, String parentId, String name, String contentType, byte[] payload)
            throws Exception {
        JsonNode initiated = jsonMapper.readTree(mockMvc.perform(post("/api/v1/uploads")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "parentId": "%s",
                                  "name": "%s",
                                  "sizeBytes": %d,
                                  "contentType": "%s"
                                }
                                """.formatted(parentId, name, payload.length, contentType)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
        HttpResponse<Void> putResponse = httpClient.send(
                HttpRequest.newBuilder(URI.create(initiated.get("uploadUrl").asString()))
                        .timeout(Duration.ofSeconds(30))
                        .header("Content-Type", contentType)
                        .PUT(HttpRequest.BodyPublishers.ofByteArray(payload))
                        .build(),
                HttpResponse.BodyHandlers.discarding());
        assertThat(putResponse.statusCode()).isBetween(200, 299);
        return readId(mockMvc.perform(post("/api/v1/uploads/" + initiated.get("uploadId").asString() + "/complete")
                        .with(csrf())
                        .cookie(session))
                .andExpect(status().isOk())
                .andReturn());
    }

    private JsonNode initiateUpload(Cookie session, String parentId, String name, long sizeBytes) throws Exception {
        return jsonMapper.readTree(mockMvc.perform(post("/api/v1/uploads")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "parentId": "%s",
                                  "name": "%s",
                                  "sizeBytes": %d,
                                  "contentType": "text/plain"
                                }
                                """.formatted(parentId, name, sizeBytes)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    private void putBytes(String uploadUrl, byte[] payload) throws Exception {
        HttpResponse<Void> response = httpClient.send(
                HttpRequest.newBuilder(URI.create(uploadUrl))
                        .timeout(Duration.ofSeconds(30))
                        .header("Content-Type", "text/plain")
                        .PUT(HttpRequest.BodyPublishers.ofByteArray(payload))
                        .build(),
                HttpResponse.BodyHandlers.discarding());
        assertThat(response.statusCode()).isBetween(200, 299);
    }

    private String rootId(Cookie session) throws Exception {
        return readId(mockMvc.perform(get("/api/v1/nodes/root").cookie(session))
                .andExpect(status().isOk())
                .andReturn());
    }

    private HttpResponse<byte[]> fetchPreview(MvcResult result) throws Exception {
        String url = jsonMapper.readTree(result.getResponse().getContentAsString()).get("previewUrl").asString();
        return httpClient.send(
                HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30)).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());
    }

    private HttpResponse<byte[]> fetchDownload(MvcResult result) throws Exception {
        String url = jsonMapper.readTree(result.getResponse().getContentAsString()).get("downloadUrl").asString();
        return httpClient.send(
                HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30)).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());
    }

    private static String header(HttpResponse<?> response, String name) {
        return response.headers().firstValue(name).orElse("");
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
