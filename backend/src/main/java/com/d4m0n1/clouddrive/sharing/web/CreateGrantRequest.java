package com.d4m0n1.clouddrive.sharing.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateGrantRequest(@NotBlank @Size(max = 254) String recipient) {

    public CreateGrantRequest {
        if (recipient != null) {
            recipient = recipient.trim();
        }
    }
}
