package com.d4m0n1.clouddrive.sharing.web;

import com.d4m0n1.clouddrive.files.web.NodeListResponse;
import com.d4m0n1.clouddrive.files.web.NodeResponse;
import com.d4m0n1.clouddrive.sharing.repository.AccessGrantRepository;
import com.d4m0n1.clouddrive.sharing.repository.PublicLinkRepository;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class SharedNodes {

    private final PublicLinkRepository links;
    private final AccessGrantRepository grants;

    public SharedNodes(PublicLinkRepository links, AccessGrantRepository grants) {
        this.links = links;
        this.grants = grants;
    }

    public NodeResponse apply(NodeResponse node) {
        boolean shared = links.existsByNodeId(node.id()) || grants.existsByNodeId(node.id());
        return node.withShared(shared);
    }

    public NodeListResponse apply(NodeListResponse list) {
        if (list.items().isEmpty()) {
            return list;
        }
        Set<UUID> ids = list.items().stream().map(NodeResponse::id).collect(Collectors.toSet());
        Set<UUID> shared = new HashSet<>();
        shared.addAll(links.findNodeIds(ids));
        shared.addAll(grants.findNodeIds(ids));
        return new NodeListResponse(list.items().stream()
                .map(item -> item.withShared(shared.contains(item.id())))
                .toList());
    }
}
