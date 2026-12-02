package com.d4m0n1.clouddrive.auth.repository;

import com.d4m0n1.clouddrive.auth.domain.Session;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SessionRepository extends JpaRepository<Session, UUID> {

    Optional<Session> findByTokenHash(byte[] tokenHash);

    List<Session> findByUserIdOrderByLastSeenAtDesc(UUID userId);

    void deleteByUserId(UUID userId);

    void deleteByUserIdAndIdNot(UUID userId, UUID id);
}
