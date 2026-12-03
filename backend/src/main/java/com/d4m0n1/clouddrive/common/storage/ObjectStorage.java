package com.d4m0n1.clouddrive.common.storage;

import java.net.URI;
import java.time.Duration;
import java.util.OptionalLong;

/**
 * Port for S3-compatible object storage. Files themselves never pass through the API.
 */
public interface ObjectStorage {

    URI createUploadUrl(String key, String contentType, long contentLength, Duration expires);

    URI createDownloadUrl(String key, String downloadFileName, Duration expires);

    URI createPreviewUrl(String key, String fileName, String responseContentType, Duration expires);

    OptionalLong objectSize(String key);

    void delete(String key);
}
