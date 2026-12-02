package com.d4m0n1.clouddrive.auth.service;

import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.common.web.ApiException;
import com.d4m0n1.clouddrive.files.service.StorageDeletionService;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountDeletionService {

    private final UserRepository users;
    private final StorageDeletionService storageDeletions;

    public AccountDeletionService(UserRepository users, StorageDeletionService storageDeletions) {
        this.users = users;
        this.storageDeletions = storageDeletions;
    }

    @Transactional
    public void deleteAccount(UUID userId) {
        User user = users.findByIdForUpdate(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired confirmation link"));
        Instant now = Instant.now();
        storageDeletions.enqueueAllForUser(user.getId(), now);
        users.delete(user);
    }

    @Transactional
    public boolean deleteUnconfirmedAccountIfEligible(UUID userId, Instant cutoff) {
        return users.findByIdForUpdate(userId)
                .filter(user -> user.getEmailConfirmedAt() == null)
                .filter(user -> user.getCreatedAt().isBefore(cutoff))
                .map(user -> {
                    storageDeletions.enqueueAllForUser(user.getId(), Instant.now());
                    users.delete(user);
                    return true;
                })
                .orElse(false);
    }
}
