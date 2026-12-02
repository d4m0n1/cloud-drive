package com.d4m0n1.clouddrive.files.service;

import com.d4m0n1.clouddrive.files.domain.NodeType;
import com.d4m0n1.clouddrive.files.domain.StorageDeletion;
import com.d4m0n1.clouddrive.files.domain.Upload;
import com.d4m0n1.clouddrive.files.repository.NodeRepository;
import com.d4m0n1.clouddrive.files.repository.StorageDeletionRepository;
import com.d4m0n1.clouddrive.files.repository.UploadRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StorageDeletionService {

    private final NodeRepository nodes;
    private final UploadRepository uploads;
    private final StorageDeletionRepository deletions;

    public StorageDeletionService(
            NodeRepository nodes,
            UploadRepository uploads,
            StorageDeletionRepository deletions) {
        this.nodes = nodes;
        this.uploads = uploads;
        this.deletions = deletions;
    }

    @Transactional
    public void enqueue(String storageKey, long sizeBytes, Instant now) {
        if (deletions.existsByStorageKey(storageKey)) {
            return;
        }
        deletions.save(new StorageDeletion(storageKey, sizeBytes, now));
    }

    /**
     * Enqueues S3 keys for a user that is about to be deleted. Call before deleting the user row.
     */
    @Transactional
    public void enqueueAllForUser(UUID ownerId, Instant now) {
        for (NodeRepository.StorageObjectRef file : nodes.findFileStorageObjects(ownerId, NodeType.FILE)) {
            enqueue(file.getStorageKey(), file.getSizeBytes(), now);
        }
        for (Upload upload : uploads.findByOwnerId(ownerId)) {
            enqueue(upload.getStorageKey(), upload.getSizeBytes(), now);
        }
    }
}
