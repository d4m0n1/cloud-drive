package com.d4m0n1.clouddrive.auth.repository;

import com.d4m0n1.clouddrive.auth.domain.EmailBlacklistEntry;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailBlacklistRepository extends JpaRepository<EmailBlacklistEntry, String> {

    boolean existsByEmail(String email);
}
