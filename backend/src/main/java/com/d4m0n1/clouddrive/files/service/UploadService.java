package com.d4m0n1.clouddrive.files.service;

import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.common.FilesProperties;
import com.d4m0n1.clouddrive.common.Ids;
import com.d4m0n1.clouddrive.common.storage.ObjectStorage;
import com.d4m0n1.clouddrive.common.storage.StorageProperties;
import com.d4m0n1.clouddrive.common.web.ApiException;
import com.d4m0n1.clouddrive.files.domain.Node;
import com.d4m0n1.clouddrive.files.domain.NodeStatus;
import com.d4m0n1.clouddrive.files.domain.NodeType;
import com.d4m0n1.clouddrive.files.domain.Upload;
import com.d4m0n1.clouddrive.files.repository.NodeRepository;
import com.d4m0n1.clouddrive.files.repository.UploadRepository;
import com.d4m0n1.clouddrive.files.web.InitiateUploadResponse;
import com.d4m0n1.clouddrive.files.web.NodeResponse;
import java.time.Instant;
import java.util.OptionalLong;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UploadService {

    private static final String NOT_FOUND = "This object no longer exists";

    private final UploadRepository uploads;
    private final NodeRepository nodes;
    private final UserRepository users;
    private final NodeNames names;
    private final QuotaService quota;
    private final StorageDeletionService storageDeletions;
    private final ObjectStorageAccess objectStorage;
    private final FilesProperties filesProperties;
    private final ObjectProvider<StorageProperties> storageProperties;

    public UploadService(
            UploadRepository uploads,
            NodeRepository nodes,
            UserRepository users,
            NodeNames names,
            QuotaService quota,
            StorageDeletionService storageDeletions,
            ObjectStorageAccess objectStorage,
            FilesProperties filesProperties,
            ObjectProvider<StorageProperties> storageProperties) {
        this.uploads = uploads;
        this.nodes = nodes;
        this.users = users;
        this.names = names;
        this.quota = quota;
        this.storageDeletions = storageDeletions;
        this.objectStorage = objectStorage;
        this.filesProperties = filesProperties;
        this.storageProperties = storageProperties;
    }

    @Transactional
    public InitiateUploadResponse initiate(
            UUID ownerId,
            UUID parentId,
            String rawName,
            long sizeBytes,
            String contentType) {
        if (sizeBytes > filesProperties.maxFileSizeBytes()) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "File is too large");
        }

        User user = lockUser(ownerId);
        Instant now = Instant.now();
        requireActiveFolder(ownerId, parentId);
        ensureRoomInFolder(ownerId, parentId);
        quota.ensureConcurrentUploadsAllowed(ownerId);
        quota.ensureUploadAllowed(user, sizeBytes);

        String desiredName = names.normalizeAndValidate(rawName);
        String storageKey = Ids.uuidV7().toString();
        Instant expiresAt = now.plus(filesProperties.incompleteUploadRetention());

        Upload upload = uploads.save(new Upload(
                Ids.uuidV7(),
                ownerId,
                parentId,
                desiredName,
                sizeBytes,
                contentType,
                storageKey,
                expiresAt,
                now));

        StorageProperties props = requireStorageProperties();
        var uploadUrl = objectStorage.require().createUploadUrl(
                storageKey,
                contentType,
                sizeBytes,
                props.uploadUrlTtl());

        return new InitiateUploadResponse(upload.getId(), uploadUrl, expiresAt);
    }

    // A rejected upload must drop its row and release the quota reservation.
    // ApiException is the HTTP response for that rejection, so it must not roll the cleanup back.
    @Transactional(noRollbackFor = ApiException.class)
    public NodeResponse complete(UUID ownerId, UUID uploadId) {
        User user = lockUser(ownerId);
        Instant now = Instant.now();
        Upload upload = uploads.findByIdAndOwnerId(uploadId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));

        ObjectStorage storage = objectStorage.require();
        OptionalLong actualSize = storage.objectSize(upload.getStorageKey());
        if (actualSize.isEmpty() || actualSize.getAsLong() != upload.getSizeBytes()) {
            failUpload(upload, now);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Uploaded file size does not match");
        }

        if (upload.getParentId() == null
                || nodes.findByIdAndOwnerIdAndStatus(upload.getParentId(), ownerId, NodeStatus.ACTIVE)
                        .filter(node -> node.getType() == NodeType.FOLDER)
                        .isEmpty()) {
            failUpload(upload, now);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Target folder is no longer available");
        }

        ensureRoomInFolder(ownerId, upload.getParentId());
        String uniqueName = allocateUniqueFileName(ownerId, upload.getParentId(), upload.getName());

        Node file = nodes.save(Node.file(
                Ids.uuidV7(),
                ownerId,
                upload.getParentId(),
                uniqueName,
                upload.getSizeBytes(),
                upload.getContentType(),
                upload.getStorageKey(),
                now));
        user.addUsedBytes(upload.getSizeBytes(), now);
        uploads.delete(upload);
        return NodeResponse.from(file);
    }

    @Transactional
    public void abort(UUID ownerId, UUID uploadId) {
        lockUser(ownerId);
        Instant now = Instant.now();
        Upload upload = uploads.findByIdAndOwnerId(uploadId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));
        failUpload(upload, now);
    }

    @Transactional
    public void cleanupExpired(Instant now) {
        for (Upload upload : uploads.findByExpiresAtBefore(now)) {
            failUpload(upload, now);
        }
    }

    private void failUpload(Upload upload, Instant now) {
        storageDeletions.enqueue(upload.getStorageKey(), upload.getSizeBytes(), now);
        uploads.delete(upload);
    }

    private User lockUser(UUID ownerId) {
        return users.findByIdForUpdate(ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required"));
    }

    private void requireActiveFolder(UUID ownerId, UUID folderId) {
        Node node = nodes.findByIdAndOwnerIdAndStatus(folderId, ownerId, NodeStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));
        if (node.getType() != NodeType.FOLDER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Target is not a folder");
        }
    }

    private void ensureRoomInFolder(UUID ownerId, UUID parentId) {
        long count = nodes.countByOwnerIdAndParentIdAndStatus(ownerId, parentId, NodeStatus.ACTIVE);
        if (count >= filesProperties.maxObjectsPerFolder()) {
            throw new ApiException(HttpStatus.CONFLICT, "Folder limit reached");
        }
    }

    private String allocateUniqueFileName(UUID ownerId, UUID parentId, String desiredName) {
        if (isNameFree(ownerId, parentId, desiredName)) {
            return desiredName;
        }
        for (int index = 1; index < 10_000; index++) {
            String candidate = names.withConflictIndex(desiredName, NodeType.FILE, index);
            if (isNameFree(ownerId, parentId, candidate)) {
                return candidate;
            }
        }
        throw new ApiException(HttpStatus.CONFLICT, "Could not allocate a unique name");
    }

    private boolean isNameFree(UUID ownerId, UUID parentId, String name) {
        return !nodes.existsByOwnerIdAndParentIdAndStatusAndNameIgnoreCase(
                ownerId, parentId, NodeStatus.ACTIVE, name);
    }

    private StorageProperties requireStorageProperties() {
        StorageProperties props = storageProperties.getIfAvailable();
        if (props == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Object storage is not configured");
        }
        return props;
    }
}
