package com.d4m0n1.clouddrive.auth.web;

import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.security.UserPrincipal;
import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String nickname,
        Instant emailConfirmedAt,
        Instant createdAt,
        String locale) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getNickname(),
                user.getEmailConfirmedAt(),
                user.getCreatedAt(),
                user.getLocale().code());
    }

    public static UserResponse from(UserPrincipal principal) {
        return new UserResponse(
                principal.id(),
                principal.email(),
                principal.nickname(),
                principal.emailConfirmedAt(),
                principal.createdAt(),
                principal.locale().code());
    }
}
