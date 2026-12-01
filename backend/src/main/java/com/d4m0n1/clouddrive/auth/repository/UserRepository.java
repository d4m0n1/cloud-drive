package com.d4m0n1.clouddrive.auth.repository;

import com.d4m0n1.clouddrive.auth.domain.User;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, UUID> {

    boolean existsByEmail(String email);

    boolean existsByNicknameIgnoreCase(String nickname);

    Optional<User> findByEmail(String email);

    Optional<User> findByNicknameIgnoreCase(String nickname);
}
