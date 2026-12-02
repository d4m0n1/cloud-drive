package com.d4m0n1.clouddrive.auth.repository;

import com.d4m0n1.clouddrive.auth.domain.User;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

    boolean existsByEmail(String email);

    boolean existsByNicknameIgnoreCase(String nickname);

    Optional<User> findByEmail(String email);

    Optional<User> findByNicknameIgnoreCase(String nickname);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            select u.id from User u
            where u.emailConfirmedAt is null and u.createdAt < :cutoff
            """)
    List<UUID> findUnconfirmedIdsCreatedBefore(@Param("cutoff") Instant cutoff);
}
