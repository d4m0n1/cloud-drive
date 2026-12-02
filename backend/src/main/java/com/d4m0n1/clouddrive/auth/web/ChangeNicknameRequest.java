package com.d4m0n1.clouddrive.auth.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ChangeNicknameRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{3,30}$") String nickname) {
}
