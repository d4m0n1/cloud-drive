package com.d4m0n1.clouddrive.files.repository;

import com.d4m0n1.clouddrive.files.domain.Upload;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UploadRepository extends JpaRepository<Upload, UUID> {

    List<Upload> findByOwnerId(UUID ownerId);
}
