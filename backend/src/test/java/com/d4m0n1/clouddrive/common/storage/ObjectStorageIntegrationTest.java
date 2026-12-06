package com.d4m0n1.clouddrive.common.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.d4m0n1.clouddrive.MailTestConfiguration;
import com.d4m0n1.clouddrive.TestcontainersConfiguration;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

@Import({TestcontainersConfiguration.class, MailTestConfiguration.class})
@SpringBootTest(properties = {
        "cloud-drive.storage.enabled=true",
        "cloud-drive.storage.create-bucket=true",
        "cloud-drive.storage.path-style-access=true",
        "cloud-drive.storage.region=us-east-1",
        "cloud-drive.storage.bucket=cloud-drive",
        "cloud-drive.storage.access-key=cloud_drive_access_key",
        "cloud-drive.storage.secret-key=cloud_drive_secret_key_local_only"
})
@Testcontainers
class ObjectStorageIntegrationTest {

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
        registry.add("cloud-drive.storage.endpoint", ObjectStorageIntegrationTest::clientEndpoint);
        registry.add("cloud-drive.storage.public-endpoint", ObjectStorageIntegrationTest::browserEndpoint);
    }

    private static String clientEndpoint() {
        return endpoint(seaweedFs.getHost());
    }

    /** A second name for the published port, so the test can tell which endpoint was signed. */
    private static String browserEndpoint() {
        String host = seaweedFs.getHost();
        String browserHost = "localhost".equals(host) ? "127.0.0.1" : "localhost";
        return endpoint(browserHost);
    }

    private static String endpoint(String host) {
        return "http://" + host + ":" + seaweedFs.getMappedPort(SEAWEED_S3_PORT);
    }

    @Autowired
    private ObjectStorage objectStorage;

    @Autowired
    private StorageProperties storageProperties;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Test
    void uploadsDownloadsAndDeletesViaPresignedUrls() throws Exception {
        String key = UUID.randomUUID().toString();
        byte[] payload = "cloud-drive-object-storage".getBytes(StandardCharsets.UTF_8);

        URI uploadUrl = objectStorage.createUploadUrl(
                key, "text/plain", payload.length, storageProperties.uploadUrlTtl());
        URI browserEndpoint = URI.create(storageProperties.presignEndpoint());
        assertThat(uploadUrl).hasHost(browserEndpoint.getHost()).hasPort(browserEndpoint.getPort());
        assertThat(uploadUrl.getHost()).isNotEqualTo(URI.create(storageProperties.endpoint()).getHost());

        HttpResponse<Void> uploadResponse = httpClient.send(
                HttpRequest.newBuilder(uploadUrl)
                        .timeout(Duration.ofSeconds(30))
                        .header("Content-Type", "text/plain")
                        .PUT(HttpRequest.BodyPublishers.ofByteArray(payload))
                        .build(),
                HttpResponse.BodyHandlers.discarding());

        assertThat(uploadResponse.statusCode()).isBetween(200, 299);
        assertThat(objectStorage.objectSize(key)).hasValue(payload.length);

        URI downloadUrl = objectStorage.createDownloadUrl(
                key, "notes.txt", storageProperties.downloadUrlTtl());

        HttpResponse<byte[]> downloadResponse = httpClient.send(
                HttpRequest.newBuilder(downloadUrl)
                        .timeout(Duration.ofSeconds(30))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofByteArray());

        assertThat(downloadResponse.statusCode()).isEqualTo(200);
        assertThat(downloadResponse.body()).isEqualTo(payload);
        assertThat(downloadResponse.headers().firstValue("Content-Disposition"))
                .hasValueSatisfying(value -> assertThat(value).contains("attachment")
                        .contains("notes.txt"));

        objectStorage.delete(key);
        assertThat(objectStorage.objectSize(key)).isEmpty();
    }

    @Test
    void objectSizeIsEmptyForMissingKey() {
        assertThat(objectStorage.objectSize(UUID.randomUUID().toString())).isEmpty();
    }
}
