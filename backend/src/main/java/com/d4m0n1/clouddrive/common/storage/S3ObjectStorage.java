package com.d4m0n1.clouddrive.common.storage;

import java.net.URI;
import java.time.Duration;
import java.util.OptionalLong;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

final class S3ObjectStorage implements ObjectStorage {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final String bucket;

    S3ObjectStorage(S3Client s3Client, S3Presigner s3Presigner, String bucket) {
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
        this.bucket = bucket;
    }

    @Override
    public URI createUploadUrl(String key, String contentType, long contentLength, Duration expires) {
        PutObjectRequest objectRequest = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(contentType)
                .contentLength(contentLength)
                .build();

        PutObjectPresignRequest presignRequest = PutObjectPresignRequest.builder()
                .signatureDuration(expires)
                .putObjectRequest(objectRequest)
                .build();

        return URI.create(s3Presigner.presignPutObject(presignRequest).url().toExternalForm());
    }

    @Override
    public URI createDownloadUrl(String key, String downloadFileName, Duration expires) {
        return presignGet(key, expires, contentDisposition("attachment", downloadFileName), null);
    }

    @Override
    public URI createPreviewUrl(String key, String fileName, String responseContentType, Duration expires) {
        return presignGet(key, expires, contentDisposition("inline", fileName), responseContentType);
    }

    private URI presignGet(String key, Duration expires, String contentDisposition, String responseContentType) {
        GetObjectRequest.Builder objectRequest = GetObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .responseContentDisposition(contentDisposition);
        if (responseContentType != null) {
            objectRequest.responseContentType(responseContentType);
        }

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(expires)
                .getObjectRequest(objectRequest.build())
                .build();

        return URI.create(s3Presigner.presignGetObject(presignRequest).url().toExternalForm());
    }

    @Override
    public OptionalLong objectSize(String key) {
        try {
            Long contentLength = s3Client.headObject(HeadObjectRequest.builder()
                            .bucket(bucket)
                            .key(key)
                            .build())
                    .contentLength();
            return contentLength == null ? OptionalLong.empty() : OptionalLong.of(contentLength);
        }
        catch (NoSuchKeyException ex) {
            return OptionalLong.empty();
        }
        catch (S3Exception ex) {
            if (ex.statusCode() == 404) {
                return OptionalLong.empty();
            }
            throw ex;
        }
    }

    @Override
    public void delete(String key) {
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .build());
    }

    private static String contentDisposition(String disposition, String fileName) {
        String safeName = fileName
                .replace('\\', '_')
                .replace('/', '_')
                .replace("\"", "");
        return disposition + "; filename=\"" + safeName + "\"";
    }
}
