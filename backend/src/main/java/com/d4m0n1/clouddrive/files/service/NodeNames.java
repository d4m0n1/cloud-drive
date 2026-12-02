package com.d4m0n1.clouddrive.files.service;

import com.d4m0n1.clouddrive.common.FilesProperties;
import com.d4m0n1.clouddrive.common.web.ApiException;
import com.d4m0n1.clouddrive.files.domain.NodeType;
import java.text.Normalizer;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class NodeNames {

    private static final Pattern FORBIDDEN_CHARS = Pattern.compile("[/\\\\:*?\"<>|\\p{Cntrl}]");

    private final FilesProperties properties;

    public NodeNames(FilesProperties properties) {
        this.properties = properties;
    }

    public String normalizeAndValidate(String rawName) {
        if (rawName == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Name is required");
        }
        String name = Normalizer.normalize(rawName, Normalizer.Form.NFC);
        if (name.length() < properties.nameMinLength() || name.length() > properties.nameMaxLength()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Name length must be between "
                            + properties.nameMinLength()
                            + " and "
                            + properties.nameMaxLength());
        }
        if (name.isBlank() || ".".equals(name) || "..".equals(name)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid name");
        }
        if (name.endsWith(" ") || name.endsWith(".")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Name must not end with a space or a dot");
        }
        if (FORBIDDEN_CHARS.matcher(name).find()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Name contains forbidden characters");
        }
        return name;
    }

    public String withConflictIndex(String desiredName, NodeType type, int index) {
        if (index < 1) {
            throw new IllegalArgumentException("index must be >= 1");
        }
        String suffix = " (" + index + ")";
        if (type == NodeType.FOLDER) {
            return fitLength(desiredName, suffix);
        }
        int dot = desiredName.lastIndexOf('.');
        if (dot <= 0) {
            return fitLength(desiredName, suffix);
        }
        String base = desiredName.substring(0, dot);
        String extension = desiredName.substring(dot);
        return fitLength(base, suffix) + extension;
    }

    private String fitLength(String base, String suffix) {
        int maxBase = properties.nameMaxLength() - suffix.length();
        if (maxBase < properties.nameMinLength()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Name is too long to resolve a conflict");
        }
        String trimmedBase = base.length() <= maxBase ? base : base.substring(0, maxBase);
        return trimmedBase + suffix;
    }
}
