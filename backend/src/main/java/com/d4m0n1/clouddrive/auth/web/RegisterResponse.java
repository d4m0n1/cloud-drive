package com.d4m0n1.clouddrive.auth.web;

import java.util.UUID;

public record RegisterResponse(UUID id, String email, String nickname) {
}
