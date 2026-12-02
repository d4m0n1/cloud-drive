package com.d4m0n1.clouddrive.auth;

import com.d4m0n1.clouddrive.auth.service.AuthCleanupService;
import com.d4m0n1.clouddrive.common.CleanupProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "cloud-drive.cleanup", name = "enabled", havingValue = "true", matchIfMissing = true)
class AuthCleanupScheduler {

    private final AuthCleanupService cleanup;

    AuthCleanupScheduler(AuthCleanupService cleanup) {
        this.cleanup = cleanup;
    }

    @Scheduled(
            fixedDelayString = "${cloud-drive.cleanup.fixed-delay}",
            initialDelayString = "${cloud-drive.cleanup.fixed-delay}")
    void runCleanup() {
        cleanup.runAll();
    }
}
