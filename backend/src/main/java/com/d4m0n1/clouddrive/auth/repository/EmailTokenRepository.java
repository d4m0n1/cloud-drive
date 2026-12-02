package com.d4m0n1.clouddrive.auth.repository;

import com.d4m0n1.clouddrive.auth.domain.EmailToken;
import com.d4m0n1.clouddrive.auth.domain.EmailTokenType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmailTokenRepository extends JpaRepository<EmailToken, UUID> {

    Optional<EmailToken> findByTokenHash(byte[] tokenHash);

    Optional<EmailToken> findByUserIdAndType(UUID userId, EmailTokenType type);

    @Modifying(clearAutomatically = true)
    @Query("delete from EmailToken t where t.expiresAt < :cutoff")
    int deleteByExpiresAtBefore(@Param("cutoff") Instant cutoff);
}
