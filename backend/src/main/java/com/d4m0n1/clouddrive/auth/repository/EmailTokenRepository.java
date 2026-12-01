package com.d4m0n1.clouddrive.auth.repository;

import com.d4m0n1.clouddrive.auth.domain.EmailToken;
import com.d4m0n1.clouddrive.auth.domain.EmailTokenType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailTokenRepository extends JpaRepository<EmailToken, UUID> {

    Optional<EmailToken> findByTokenHash(byte[] tokenHash);

    Optional<EmailToken> findByUserIdAndType(UUID userId, EmailTokenType type);
}
