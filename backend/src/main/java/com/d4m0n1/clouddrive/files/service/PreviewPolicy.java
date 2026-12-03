package com.d4m0n1.clouddrive.files.service;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Decides whether a stored content type may be opened in the browser.
 * Text is always served as plain text so HTML inside a text file is not rendered.
 */
public final class PreviewPolicy {

    static final String TEXT_RESPONSE_TYPE = "text/plain; charset=utf-8";

    private static final Set<String> IMAGES = Set.of("image/jpeg", "image/png", "image/gif", "image/webp");

    private static final Set<String> TEXT_APPLICATIONS = Set.of(
            "application/json",
            "application/ld+json",
            "application/javascript",
            "application/x-javascript",
            "application/ecmascript",
            "application/xml",
            "application/yaml",
            "application/x-yaml",
            "application/toml",
            "application/x-toml",
            "application/sql",
            "application/x-sql",
            "application/graphql",
            "application/x-sh",
            "application/x-shellscript",
            "application/typescript",
            "application/x-typescript",
            "application/x-httpd-php");

    private PreviewPolicy() {
    }

    public record Target(String responseContentType) {
    }

    public static Optional<Target> target(
            String rawContentType,
            Long sizeBytes,
            long textMaxBytes,
            long imageMaxBytes,
            long pdfMaxBytes) {
        String type = mediaType(rawContentType);
        if (type.isEmpty() || sizeBytes == null || sizeBytes < 0 || unsafe(type)) {
            return Optional.empty();
        }
        if (IMAGES.contains(type)) {
            return within(sizeBytes, imageMaxBytes) ? Optional.of(new Target(type)) : Optional.empty();
        }
        if ("application/pdf".equals(type)) {
            return within(sizeBytes, pdfMaxBytes) ? Optional.of(new Target(type)) : Optional.empty();
        }
        if (type.startsWith("text/") || textApplication(type)) {
            return within(sizeBytes, textMaxBytes) ? Optional.of(new Target(TEXT_RESPONSE_TYPE)) : Optional.empty();
        }
        return Optional.empty();
    }

    private static boolean textApplication(String type) {
        return TEXT_APPLICATIONS.contains(type) || type.endsWith("+json") || type.endsWith("+xml");
    }

    private static boolean unsafe(String type) {
        return type.contains("html") || type.contains("svg");
    }

    private static boolean within(long sizeBytes, long maxBytes) {
        return sizeBytes <= maxBytes;
    }

    private static String mediaType(String rawContentType) {
        if (rawContentType == null) {
            return "";
        }
        String value = rawContentType.trim().toLowerCase(Locale.ROOT);
        int semicolon = value.indexOf(';');
        if (semicolon >= 0) {
            value = value.substring(0, semicolon).trim();
        }
        return value;
    }
}
