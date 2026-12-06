package com.d4m0n1.clouddrive.auth.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ChangeLocaleRequest(@NotBlank @Pattern(regexp = "ru|en") String locale) {
}
