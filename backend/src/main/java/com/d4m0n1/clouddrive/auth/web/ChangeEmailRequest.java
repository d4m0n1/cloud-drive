package com.d4m0n1.clouddrive.auth.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record ChangeEmailRequest(@NotBlank @Email @Size(max = 254) String newEmail) {

    public ChangeEmailRequest {
        if (newEmail != null) {
            newEmail = newEmail.trim().toLowerCase(Locale.ROOT);
        }
    }
}
