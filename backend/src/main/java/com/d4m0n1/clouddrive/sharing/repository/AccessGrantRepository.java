package com.d4m0n1.clouddrive.sharing.repository;

import com.d4m0n1.clouddrive.sharing.domain.AccessGrant;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccessGrantRepository extends JpaRepository<AccessGrant, UUID> {

    List<AccessGrant> findByNodeId(UUID nodeId);

    @Query("""
            select g from AccessGrant g
            where g.nodeId in (select n.id from Node n where n.ownerId = :ownerId)
            """)
    List<AccessGrant> findByOwnerId(@Param("ownerId") UUID ownerId);

    List<AccessGrant> findByGranteeId(UUID granteeId);

    List<AccessGrant> findByGranteeEmail(String granteeEmail);

    Optional<AccessGrant> findByNodeIdAndGranteeId(UUID nodeId, UUID granteeId);

    Optional<AccessGrant> findByNodeIdAndGranteeEmail(UUID nodeId, String granteeEmail);

    boolean existsByNodeId(UUID nodeId);

    boolean existsByNodeIdAndGranteeId(UUID nodeId, UUID granteeId);

    @Query("select g.nodeId from AccessGrant g where g.nodeId in :ids")
    List<UUID> findNodeIds(@Param("ids") Collection<UUID> ids);

    @Modifying(clearAutomatically = true)
    @Query("delete from AccessGrant g where g.expiresAt is not null and g.expiresAt < :cutoff")
    int deleteByExpiresAtBefore(@Param("cutoff") Instant cutoff);
}
