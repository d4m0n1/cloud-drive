package com.d4m0n1.clouddrive.files.repository;

import com.d4m0n1.clouddrive.files.domain.StorageDeletion;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StorageDeletionRepository extends JpaRepository<StorageDeletion, Long> {

    Optional<StorageDeletion> findByStorageKey(String storageKey);

    boolean existsByStorageKey(String storageKey);

    @Query("select coalesce(sum(d.sizeBytes), 0) from StorageDeletion d")
    long sumSizeBytes();

    @Query(value = """
            select *
            from storage_deletions
            where next_attempt_at <= :now
            order by next_attempt_at
            limit :batchSize
            for update skip locked
            """, nativeQuery = true)
    List<StorageDeletion> lockDueBatch(@Param("now") Instant now, @Param("batchSize") int batchSize);
}
