package com.d4m0n1.clouddrive.auth.repository;

import com.d4m0n1.clouddrive.auth.domain.Session;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SessionRepository extends JpaRepository<Session, UUID> {

    Optional<Session> findByTokenHash(byte[] tokenHash);

    List<Session> findByUserIdOrderByLastSeenAtDesc(UUID userId);

    void deleteByUserId(UUID userId);

    void deleteByUserIdAndIdNot(UUID userId, UUID id);

    @Modifying(clearAutomatically = true)
    @Query("delete from Session s where s.expiresAt < :cutoff")
    int deleteByExpiresAtBefore(@Param("cutoff") Instant cutoff);
}
