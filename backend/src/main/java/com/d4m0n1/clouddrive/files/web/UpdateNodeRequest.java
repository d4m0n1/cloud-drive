package com.d4m0n1.clouddrive.files.web;

import java.util.UUID;

public record UpdateNodeRequest(String name, UUID parentId) {
}
