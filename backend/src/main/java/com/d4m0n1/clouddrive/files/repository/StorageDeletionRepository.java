package com.d4m0n1.clouddrive.files.repository;

import com.d4m0n1.clouddrive.files.domain.StorageDeletion;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StorageDeletionRepository extends JpaRepository<StorageDeletion, Long> {

    Optional<StorageDeletion> findByStorageKey(String storageKey);

    boolean existsByStorageKey(String storageKey);
}
