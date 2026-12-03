package com.d4m0n1.clouddrive.files;

import com.d4m0n1.clouddrive.files.service.StorageDeletionProcessor;
import com.d4m0n1.clouddrive.files.service.TrashService;
import com.d4m0n1.clouddrive.files.service.UploadService;
import java.time.Instant;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "cloud-drive.cleanup", name = "enabled", havingValue = "true", matchIfMissing = true)
class FilesCleanupScheduler {

    private final UploadService uploads;
    private final TrashService trash;
    private final StorageDeletionProcessor deletions;

    FilesCleanupScheduler(UploadService uploads, TrashService trash, StorageDeletionProcessor deletions) {
        this.uploads = uploads;
        this.trash = trash;
        this.deletions = deletions;
    }

    @Scheduled(
            fixedDelayString = "${cloud-drive.cleanup.fixed-delay}",
            initialDelayString = "${cloud-drive.cleanup.fixed-delay}")
    void runCleanup() {
        Instant now = Instant.now();
        uploads.cleanupExpired(now);
        trash.purgeExpired(now);
        deletions.processDue(now);
    }
}
