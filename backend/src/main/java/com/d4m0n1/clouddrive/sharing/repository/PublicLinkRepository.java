package com.d4m0n1.clouddrive.sharing.repository;

import com.d4m0n1.clouddrive.sharing.domain.PublicLink;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PublicLinkRepository extends JpaRepository<PublicLink, UUID> {

    Optional<PublicLink> findByNodeId(UUID nodeId);

    Optional<PublicLink> findByToken(String token);

    @Query("""
            select l from PublicLink l
            where l.nodeId in (select n.id from Node n where n.ownerId = :ownerId)
            """)
    List<PublicLink> findByOwnerId(@Param("ownerId") UUID ownerId);

    boolean existsByNodeId(UUID nodeId);

    List<PublicLink> findByNodeIdIn(Collection<UUID> nodeIds);

    @Query("select l.nodeId from PublicLink l where l.nodeId in :ids")
    List<UUID> findNodeIds(@Param("ids") Collection<UUID> ids);
}
