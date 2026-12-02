package com.d4m0n1.clouddrive.auth.service;

import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.common.web.ApiException;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deletes a user account. File/object cleanup via storage_deletions will be added with the files module.
 */
@Service
public class AccountDeletionService {

    private final UserRepository users;

    public AccountDeletionService(UserRepository users) {
        this.users = users;
    }

    @Transactional
    public void deleteAccount(UUID userId) {
        User user = users.findByIdForUpdate(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired confirmation link"));
        // Cascades remove sessions, email_tokens, etc. Storage queue comes with files.
        users.delete(user);
    }

    @Transactional
    public boolean deleteUnconfirmedAccountIfEligible(UUID userId, Instant cutoff) {
        return users.findByIdForUpdate(userId)
                .filter(user -> user.getEmailConfirmedAt() == null)
                .filter(user -> user.getCreatedAt().isBefore(cutoff))
                .map(user -> {
                    users.delete(user);
                    return true;
                })
                .orElse(false);
    }
}
