package com.d4m0n1.clouddrive.files.service;

import com.d4m0n1.clouddrive.common.Ids;
import com.d4m0n1.clouddrive.files.domain.Node;
import com.d4m0n1.clouddrive.files.repository.NodeRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RootFolderService {

    private final NodeRepository nodes;

    public RootFolderService(NodeRepository nodes) {
        this.nodes = nodes;
    }

    @Transactional
    public Node createForUser(UUID ownerId, Instant createdAt) {
        return nodes.save(Node.rootFolder(Ids.uuidV7(), ownerId, createdAt));
    }
}
