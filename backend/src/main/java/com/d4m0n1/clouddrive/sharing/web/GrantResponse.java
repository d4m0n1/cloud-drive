package com.d4m0n1.clouddrive.sharing.web;

import java.util.UUID;

public record GrantResponse(UUID id, String recipient) {
}
