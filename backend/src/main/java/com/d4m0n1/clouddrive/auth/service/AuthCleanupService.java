package com.d4m0n1.clouddrive.auth.service;

import com.d4m0n1.clouddrive.auth.repository.EmailTokenRepository;
import com.d4m0n1.clouddrive.auth.repository.SessionRepository;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.common.TokenProperties;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthCleanupService {

    private static final Logger log = LoggerFactory.getLogger(AuthCleanupService.class);

    private final UserRepository users;
    private final EmailTokenRepository tokens;
    private final SessionRepository sessions;
    private final AccountDeletionService accountDeletion;
    private final TokenProperties tokenProperties;

    public AuthCleanupService(
            UserRepository users,
            EmailTokenRepository tokens,
            SessionRepository sessions,
            AccountDeletionService accountDeletion,
            TokenProperties tokenProperties) {
        this.users = users;
        this.tokens = tokens;
        this.sessions = sessions;
        this.accountDeletion = accountDeletion;
        this.tokenProperties = tokenProperties;
    }

    public int cleanupUnconfirmedAccounts() {
        Instant cutoff = Instant.now().minus(tokenProperties.emailConfirmationTtl());
        List<UUID> ids = users.findUnconfirmedIdsCreatedBefore(cutoff);
        int deleted = 0;
        for (UUID id : ids) {
            if (accountDeletion.deleteUnconfirmedAccountIfEligible(id, cutoff)) {
                deleted++;
            }
        }
        if (deleted > 0) {
            log.info("Deleted {} unconfirmed account(s) older than {}", deleted, cutoff);
        }
        return deleted;
    }

    @Transactional
    public int cleanupExpiredTokens() {
        int deleted = tokens.deleteByExpiresAtBefore(Instant.now());
        if (deleted > 0) {
            log.info("Deleted {} expired email token(s)", deleted);
        }
        return deleted;
    }

    @Transactional
    public int cleanupExpiredSessions() {
        int deleted = sessions.deleteByExpiresAtBefore(Instant.now());
        if (deleted > 0) {
            log.info("Deleted {} expired session(s)", deleted);
        }
        return deleted;
    }

    public void runAll() {
        cleanupUnconfirmedAccounts();
        cleanupExpiredTokens();
        cleanupExpiredSessions();
    }
}
