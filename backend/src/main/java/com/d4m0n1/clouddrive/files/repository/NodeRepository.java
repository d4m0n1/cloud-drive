package com.d4m0n1.clouddrive.files.repository;

import com.d4m0n1.clouddrive.files.domain.Node;
import com.d4m0n1.clouddrive.files.domain.NodeStatus;
import com.d4m0n1.clouddrive.files.domain.NodeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NodeRepository extends JpaRepository<Node, UUID> {

    Optional<Node> findByOwnerIdAndParentIdIsNullAndTrashedAtIsNull(UUID ownerId);

    Optional<Node> findByIdAndOwnerIdAndStatus(UUID id, UUID ownerId, NodeStatus status);

    List<Node> findByOwnerIdAndParentIdAndStatus(UUID ownerId, UUID parentId, NodeStatus status);

    List<Node> findByOwnerIdAndParentId(UUID ownerId, UUID parentId);

    List<Node> findByOwnerIdAndTrashedAtIsNotNull(UUID ownerId);

    Optional<Node> findByIdAndOwnerIdAndTrashedAtIsNotNull(UUID id, UUID ownerId);

    List<Node> findByTrashedAtIsNotNullAndTrashedAtBefore(Instant cutoff);

    long countByOwnerIdAndParentIdAndStatus(UUID ownerId, UUID parentId, NodeStatus status);

    boolean existsByOwnerIdAndParentIdAndStatusAndNameIgnoreCase(
            UUID ownerId, UUID parentId, NodeStatus status, String name);

    boolean existsByOwnerIdAndParentIdAndStatusAndNameIgnoreCaseAndIdNot(
            UUID ownerId, UUID parentId, NodeStatus status, String name, UUID id);

    @Query("select coalesce(sum(u.usedBytes), 0) from User u")
    long sumUsedBytesAllUsers();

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
