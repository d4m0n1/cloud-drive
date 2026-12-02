package com.d4m0n1.clouddrive.files.web;

import jakarta.validation.constraints.NotBlank;

public record CreateFolderRequest(@NotBlank String name) {
}
