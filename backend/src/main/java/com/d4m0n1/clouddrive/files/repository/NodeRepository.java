package com.d4m0n1.clouddrive.files.repository;

import com.d4m0n1.clouddrive.files.domain.Node;
import com.d4m0n1.clouddrive.files.domain.NodeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NodeRepository extends JpaRepository<Node, UUID> {

    Optional<Node> findByOwnerIdAndParentIdIsNullAndTrashedAtIsNull(UUID ownerId);

    @Query("""
            select n.storageKey as storageKey, n.sizeBytes as sizeBytes
            from Node n
            where n.ownerId = :ownerId
              and n.type = :type
              and n.storageKey is not null
            """)
    List<StorageObjectRef> findFileStorageObjects(@Param("ownerId") UUID ownerId, @Param("type") NodeType type);

    interface StorageObjectRef {
        String getStorageKey();

        Long getSizeBytes();
    }
}
