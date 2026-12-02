package com.d4m0n1.clouddrive.auth.web;

import jakarta.validation.constraints.NotBlank;

public record DeleteAccountRequest(@NotBlank String password) {
}
