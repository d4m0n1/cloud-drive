package com.d4m0n1.clouddrive.files.service;

import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.common.FilesProperties;
import com.d4m0n1.clouddrive.common.web.ApiException;
import com.d4m0n1.clouddrive.files.repository.NodeRepository;
import com.d4m0n1.clouddrive.files.repository.StorageDeletionRepository;
import com.d4m0n1.clouddrive.files.repository.UploadRepository;
import com.d4m0n1.clouddrive.files.web.QuotaResponse;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QuotaService {

    private final UploadRepository uploads;
    private final NodeRepository nodes;
    private final StorageDeletionRepository deletions;
    private final FilesProperties properties;

    public QuotaService(
            UploadRepository uploads,
            NodeRepository nodes,
            StorageDeletionRepository deletions,
            FilesProperties properties) {
        this.uploads = uploads;
        this.nodes = nodes;
        this.deletions = deletions;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public QuotaResponse forUser(User user) {
        long reserved = uploads.sumSizeBytesByOwnerId(user.getId());
        long total = totalQuotaBytes(user);
        return new QuotaResponse(user.getUsedBytes(), reserved, total);
    }

    public long totalQuotaBytes(User user) {
        // Paid purchases come later; MVP uses free base quota only.
        return user.getBaseQuotaBytes();
    }

    public void ensureUploadAllowed(User user, long newSizeBytes) {
        long reserved = uploads.sumSizeBytesByOwnerId(user.getId());
        long total = totalQuotaBytes(user);
        if (user.getUsedBytes() + reserved + newSizeBytes > total) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "Not enough free space");
        }
        ensureServiceWideCapacity(newSizeBytes);
    }

    public void ensureServiceWideCapacity(long newSizeBytes) {
        long used = nodes.sumUsedBytesAllUsers()
                + uploads.sumSizeBytes()
                + deletions.sumSizeBytes();
        if (used + newSizeBytes > properties.serviceStorageLimitBytes()) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "The service is temporarily not accepting new files");
        }
    }

    public void ensureConcurrentUploadsAllowed(UUID ownerId) {
        if (uploads.countByOwnerId(ownerId) >= properties.maxConcurrentUploads()) {
            throw new ApiException(HttpStatus.CONFLICT, "Too many concurrent uploads");
        }
    }
}
