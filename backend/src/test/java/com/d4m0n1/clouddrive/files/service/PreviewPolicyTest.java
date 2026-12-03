package com.d4m0n1.clouddrive.files.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class PreviewPolicyTest {

    private static final long TEXT_MAX = 1_000_000L;
    private static final long IMAGE_MAX = 20_000_000L;
    private static final long PDF_MAX = 50_000_000L;

    @Test
    void allowsImagesPdfAndTextWithinLimits() {
        assertThat(target("image/jpeg", IMAGE_MAX)).contains(new PreviewPolicy.Target("image/jpeg"));
        assertThat(target("image/png", 1)).contains(new PreviewPolicy.Target("image/png"));
        assertThat(target("image/gif", 1)).contains(new PreviewPolicy.Target("image/gif"));
        assertThat(target("image/webp", 1)).contains(new PreviewPolicy.Target("image/webp"));
        assertThat(target("application/pdf", PDF_MAX)).contains(new PreviewPolicy.Target("application/pdf"));
        assertThat(target("text/plain", TEXT_MAX)).contains(new PreviewPolicy.Target(PreviewPolicy.TEXT_RESPONSE_TYPE));
        assertThat(target("Text/Markdown; charset=UTF-8", 12))
                .contains(new PreviewPolicy.Target(PreviewPolicy.TEXT_RESPONSE_TYPE));
        assertThat(target("application/json", 12))
                .contains(new PreviewPolicy.Target(PreviewPolicy.TEXT_RESPONSE_TYPE));
        assertThat(target("application/yaml", 12))
                .contains(new PreviewPolicy.Target(PreviewPolicy.TEXT_RESPONSE_TYPE));
    }

    @Test
    void rejectsHtmlSvgUnknownTypesAndFilesOverTheLimit() {
        assertThat(target("text/html", 10)).isEmpty();
        assertThat(target("text/html; charset=utf-8", 10)).isEmpty();
        assertThat(target("application/xhtml+xml", 10)).isEmpty();
        assertThat(target("image/svg+xml", 10)).isEmpty();
        assertThat(target("image/jpg", 10)).isEmpty();
        assertThat(target("application/octet-stream", 10)).isEmpty();
        assertThat(target("text/plain", TEXT_MAX + 1)).isEmpty();
        assertThat(target("image/png", IMAGE_MAX + 1)).isEmpty();
        assertThat(target("application/pdf", PDF_MAX + 1)).isEmpty();
        assertThat(target(null, 10)).isEmpty();
        assertThat(PreviewPolicy.target("text/plain", null, TEXT_MAX, IMAGE_MAX, PDF_MAX)).isEmpty();
    }

    private static Optional<PreviewPolicy.Target> target(String contentType, long sizeBytes) {
        return PreviewPolicy.target(contentType, sizeBytes, TEXT_MAX, IMAGE_MAX, PDF_MAX);
    }
}
