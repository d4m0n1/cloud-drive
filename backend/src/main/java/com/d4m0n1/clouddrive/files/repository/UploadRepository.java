package com.d4m0n1.clouddrive.files.repository;

import com.d4m0n1.clouddrive.files.domain.Upload;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UploadRepository extends JpaRepository<Upload, UUID> {

    List<Upload> findByOwnerId(UUID ownerId);

    Optional<Upload> findByIdAndOwnerId(UUID id, UUID ownerId);

    long countByOwnerId(UUID ownerId);

    @Query("select coalesce(sum(u.sizeBytes), 0) from Upload u where u.ownerId = :ownerId")
    long sumSizeBytesByOwnerId(@Param("ownerId") UUID ownerId);

    @Query("select coalesce(sum(u.sizeBytes), 0) from Upload u")
    long sumSizeBytes();

    List<Upload> findByExpiresAtBefore(Instant cutoff);
}
