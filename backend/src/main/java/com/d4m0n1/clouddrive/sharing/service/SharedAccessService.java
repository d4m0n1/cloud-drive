package com.d4m0n1.clouddrive.sharing.service;

import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.common.web.ApiException;
import com.d4m0n1.clouddrive.files.domain.NodeStatus;
import com.d4m0n1.clouddrive.files.domain.NodeType;
import com.d4m0n1.clouddrive.files.service.NodeRef;
import com.d4m0n1.clouddrive.files.service.NodeService;
import com.d4m0n1.clouddrive.files.web.DownloadUrlResponse;
import com.d4m0n1.clouddrive.files.web.NodeListResponse;
import com.d4m0n1.clouddrive.files.web.NodeResponse;
import com.d4m0n1.clouddrive.files.web.PreviewUrlResponse;
import com.d4m0n1.clouddrive.sharing.domain.AccessGrant;
import com.d4m0n1.clouddrive.sharing.domain.PublicLink;
import com.d4m0n1.clouddrive.sharing.repository.AccessGrantRepository;
import com.d4m0n1.clouddrive.sharing.repository.PublicLinkRepository;
import com.d4m0n1.clouddrive.sharing.web.SharedListResponse;
import com.d4m0n1.clouddrive.sharing.web.SharedNodeResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SharedAccessService {

    private static final String NOT_FOUND = "This object no longer exists";
    private static final String LINK_UNAVAILABLE = "Link unavailable";

    private final PublicLinkRepository links;
    private final AccessGrantRepository grants;
    private final NodeService nodes;
    private final UserRepository users;

    public SharedAccessService(
            PublicLinkRepository links,
            AccessGrantRepository grants,
            NodeService nodes,
            UserRepository users) {
        this.links = links;
        this.grants = grants;
        this.nodes = nodes;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public NodeResponse publicNode(String token, UUID nodeId) {
        return readableThroughLink(token, nodeId).toResponse();
    }

    @Transactional(readOnly = true)
    public NodeResponse publicRoot(String token) {
        PublicLink link = requireLink(token);
        return readableThroughLink(token, link.getNodeId()).toResponse();
    }

    @Transactional(readOnly = true)
    public NodeListResponse publicChildren(String token, UUID folderId) {
        readableThroughLink(token, folderId);
        return new NodeListResponse(nodes.listActiveChildren(folderId).stream().map(NodeRef::toResponse).toList());
    }

    @Transactional(readOnly = true)
    public DownloadUrlResponse publicDownload(String token, UUID nodeId) {
        NodeRef node = readableThroughLink(token, nodeId);
        if (node.type() != NodeType.FILE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only files can be downloaded");
        }
        try {
            return nodes.downloadActiveFile(nodeId);
        }
        catch (ApiException ex) {
            if (ex.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                throw linkUnavailable();
            }
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public PreviewUrlResponse publicPreview(String token, UUID nodeId) {
        NodeRef node = readableThroughLink(token, nodeId);
        if (node.type() != NodeType.FILE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only files can be previewed");
        }
        try {
            return nodes.previewActiveFile(nodeId);
        }
        catch (ApiException ex) {
            if (ex.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                throw linkUnavailable();
            }
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public SharedListResponse listShared(UUID userId) {
        requireConfirmed(userId);
        List<SharedNodeResponse> items = new ArrayList<>();
        for (AccessGrant grant : grants.findByGranteeId(userId)) {
            NodeRef node = nodes.find(grant.getNodeId())
                    .filter(found -> found.status() == NodeStatus.ACTIVE)
                    .orElse(null);
            if (node == null || ownerBlocked(node.ownerId()) || coveredByAncestor(userId, node)) {
                continue;
            }
            String ownerNickname = users.findById(node.ownerId()).map(User::getNickname).orElse("");
            items.add(new SharedNodeResponse(
                    node.id(),
                    node.type(),
                    node.name(),
                    node.sizeBytes(),
                    node.contentType(),
                    ownerNickname,
                    grant.getCreatedAt(),
                    node.createdAt(),
                    node.updatedAt()));
        }
        items.sort(Comparator
                .comparing(SharedNodeResponse::type)
                .thenComparing(SharedNodeResponse::name, String.CASE_INSENSITIVE_ORDER));
        return new SharedListResponse(items);
    }

    @Transactional
    public void removeShared(UUID userId, UUID nodeId) {
        requireConfirmed(userId);
        AccessGrant grant = grants.findByNodeIdAndGranteeId(nodeId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));
        grants.delete(grant);
    }

    @Transactional(readOnly = true)
    public NodeResponse sharedNode(UUID userId, UUID nodeId) {
        requireSharedAccess(userId, nodeId);
        return nodes.requireActive(nodeId).toResponse();
    }

    @Transactional(readOnly = true)
    public NodeListResponse sharedChildren(UUID userId, UUID folderId) {
        requireSharedAccess(userId, folderId);
        return new NodeListResponse(nodes.listActiveChildren(folderId).stream().map(NodeRef::toResponse).toList());
    }

    @Transactional(readOnly = true)
    public DownloadUrlResponse sharedDownload(UUID userId, UUID nodeId) {
        NodeRef node = requireSharedAccess(userId, nodeId);
        if (node.type() != NodeType.FILE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only files can be downloaded");
        }
        return nodes.downloadActiveFile(nodeId);
    }

    @Transactional(readOnly = true)
    public PreviewUrlResponse sharedPreview(UUID userId, UUID nodeId) {
        NodeRef node = requireSharedAccess(userId, nodeId);
        if (node.type() != NodeType.FILE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only files can be previewed");
        }
        return nodes.previewActiveFile(nodeId);
    }

    private NodeRef readableThroughLink(String token, UUID nodeId) {
        PublicLink link = requireLink(token);
        NodeRef node = nodes.find(nodeId)
                .filter(found -> found.status() == NodeStatus.ACTIVE)
                .orElseThrow(this::linkUnavailable);
        if (ownerBlocked(node.ownerId())) {
            throw linkUnavailable();
        }
        List<UUID> ancestors = nodes.activeAncestorIds(node.id());
        if (!ancestors.contains(link.getNodeId())) {
            throw linkUnavailable();
        }
        return node;
    }

    private NodeRef requireSharedAccess(UUID userId, UUID nodeId) {
        requireConfirmed(userId);
        NodeRef node = nodes.find(nodeId)
                .filter(found -> found.status() == NodeStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));
        if (ownerBlocked(node.ownerId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND);
        }
        boolean allowed = nodes.activeAncestorIds(node.id()).stream()
                .anyMatch(id -> grants.existsByNodeIdAndGranteeId(id, userId));
        if (!allowed) {
            throw new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND);
        }
        return node;
    }

    private boolean coveredByAncestor(UUID userId, NodeRef node) {
        return nodes.activeAncestorIds(node.id()).stream()
                .anyMatch(id -> !id.equals(node.id()) && grants.existsByNodeIdAndGranteeId(id, userId));
    }

    private void requireConfirmed(UUID userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required"));
        if (user.getEmailConfirmedAt() == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Confirm your email to open shared files");
        }
    }

    private boolean ownerBlocked(UUID ownerId) {
        return users.findById(ownerId).map(user -> user.isBlocked(Instant.now())).orElse(true);
    }

    private PublicLink requireLink(String token) {
        return links.findByToken(token).orElseThrow(this::linkUnavailable);
    }

    private ApiException linkUnavailable() {
        return new ApiException(HttpStatus.NOT_FOUND, LINK_UNAVAILABLE);
    }
}
