package com.d4m0n1.clouddrive.files.web;

public record QuotaResponse(long usedBytes, long reservedBytes, long totalBytes) {
}
