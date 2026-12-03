package com.d4m0n1.clouddrive.sharing;

import com.d4m0n1.clouddrive.sharing.service.SharingService;
import java.time.Instant;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "cloud-drive.cleanup", name = "enabled", havingValue = "true", matchIfMissing = true)
class SharingCleanupScheduler {

    private final SharingService sharing;

    SharingCleanupScheduler(SharingService sharing) {
        this.sharing = sharing;
    }

    @Scheduled(
            fixedDelayString = "${cloud-drive.cleanup.fixed-delay}",
            initialDelayString = "${cloud-drive.cleanup.fixed-delay}")
    void runCleanup() {
        sharing.purgeExpired(Instant.now());
    }
}
