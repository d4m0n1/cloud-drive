package com.d4m0n1.clouddrive.auth.security;

import com.d4m0n1.clouddrive.auth.domain.Role;
import com.d4m0n1.clouddrive.auth.domain.User;
import java.util.UUID;

public record UserPrincipal(
        UUID id,
        UUID sessionId,
        String email,
        String nickname,
        Role role,
        boolean emailConfirmed) {

    public static UserPrincipal from(User user, UUID sessionId) {
        return new UserPrincipal(
                user.getId(),
                sessionId,
                user.getEmail(),
                user.getNickname(),
                user.getRole(),
                user.getEmailConfirmedAt() != null);
    }
}
