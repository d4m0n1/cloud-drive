package com.d4m0n1.clouddrive.common.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class StoragePropertiesTest {

    @Test
    void presignEndpointFallsBackToEndpointWhenPublicEndpointIsMissing() {
        assertThat(properties(null).presignEndpoint()).isEqualTo("http://seaweedfs:8333");
        assertThat(properties("  ").presignEndpoint()).isEqualTo("http://seaweedfs:8333");
    }

    @Test
    void presignEndpointUsesPublicEndpointWhenSet() {
        assertThat(properties("http://localhost:8333").presignEndpoint()).isEqualTo("http://localhost:8333");
    }

    private static StorageProperties properties(String publicEndpoint) {
        return new StorageProperties(
                true,
                "http://seaweedfs:8333",
                publicEndpoint,
                "us-east-1",
                "cloud-drive",
                "access",
                "secret",
                true,
                true,
                Duration.ofMinutes(15),
                Duration.ofMinutes(5));
    }
}
