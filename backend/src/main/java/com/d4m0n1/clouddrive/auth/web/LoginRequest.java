package com.d4m0n1.clouddrive.auth.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Size(max = 254) String login,
        @NotBlank @Size(min = 8, max = 128) String password) {
}
