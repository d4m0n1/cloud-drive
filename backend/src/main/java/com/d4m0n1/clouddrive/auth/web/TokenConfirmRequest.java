package com.d4m0n1.clouddrive.auth.web;

import jakarta.validation.constraints.NotBlank;

public record TokenConfirmRequest(@NotBlank String token) {
}
