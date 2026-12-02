package com.d4m0n1.clouddrive.files.service;

import com.d4m0n1.clouddrive.common.storage.ObjectStorage;
import com.d4m0n1.clouddrive.files.domain.StorageDeletion;
import com.d4m0n1.clouddrive.files.repository.StorageDeletionRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StorageDeletionProcessor {

    private static final Logger log = LoggerFactory.getLogger(StorageDeletionProcessor.class);
    private static final int BATCH_SIZE = 50;

    private final StorageDeletionRepository deletions;
    private final ObjectProvider<ObjectStorage> storage;

    public StorageDeletionProcessor(
            StorageDeletionRepository deletions,
            ObjectProvider<ObjectStorage> storage) {
        this.deletions = deletions;
        this.storage = storage;
    }

    @Transactional
    public int processDue(Instant now) {
        ObjectStorage objectStorage = storage.getIfAvailable();
        if (objectStorage == null) {
            return 0;
        }

        List<StorageDeletion> due = deletions.lockDueBatch(now, BATCH_SIZE);
        int processed = 0;
        for (StorageDeletion deletion : due) {
            try {
                objectStorage.delete(deletion.getStorageKey());
                deletions.delete(deletion);
                processed++;
            }
            catch (RuntimeException ex) {
                Instant nextAttempt = now.plus(backoff(deletion.getAttempts() + 1));
                deletion.recordFailure(trimError(ex), nextAttempt);
                log.warn(
                        "Failed to delete storage key {} (attempt {})",
                        deletion.getStorageKey(),
                        deletion.getAttempts(),
                        ex);
            }
        }
        return processed;
    }

    private static Duration backoff(int attempts) {
        int capped = Math.clamp(attempts, 1, 10);
        return Duration.ofMinutes(1L << (capped - 1));
    }

    private static String trimError(RuntimeException ex) {
        String message = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
        return message.length() <= 2000 ? message : message.substring(0, 2000);
    }
}
