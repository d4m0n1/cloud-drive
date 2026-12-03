package com.d4m0n1.clouddrive.files.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.d4m0n1.clouddrive.common.FilesProperties;
import com.d4m0n1.clouddrive.common.web.ApiException;
import com.d4m0n1.clouddrive.files.domain.NodeType;
import org.junit.jupiter.api.Test;

class NodeNamesTest {

    private final NodeNames names = new NodeNames(new FilesProperties(
            32, 1000, 1, 255, 500_000_000L, 3, java.time.Duration.ofHours(24), java.time.Duration.ofDays(7), 50_000_000_000L,
            1_000_000L, 20_000_000L, 50_000_000L));

    @Test
    void normalizesToNfc() {
        String decomposed = "и\u0306"; // й as и + combining breve
        assertThat(names.normalizeAndValidate(decomposed)).isEqualTo("й");
    }

    @Test
    void rejectsForbiddenNames() {
        assertThatThrownBy(() -> names.normalizeAndValidate(".")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> names.normalizeAndValidate("a/b")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> names.normalizeAndValidate("ends.")).isInstanceOf(ApiException.class);
    }

    @Test
    void conflictIndexForFolderAndFile() {
        assertThat(names.withConflictIndex("Photos", NodeType.FOLDER, 1)).isEqualTo("Photos (1)");
        assertThat(names.withConflictIndex("report.pdf", NodeType.FILE, 2)).isEqualTo("report (2).pdf");
    }
}
