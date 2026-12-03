package com.d4m0n1.clouddrive.files.service;

import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.common.FilesProperties;
import com.d4m0n1.clouddrive.common.Ids;
import com.d4m0n1.clouddrive.common.storage.StorageProperties;
import com.d4m0n1.clouddrive.common.web.ApiException;
import com.d4m0n1.clouddrive.files.domain.Node;
import com.d4m0n1.clouddrive.files.domain.NodeStatus;
import com.d4m0n1.clouddrive.files.domain.NodeType;
import com.d4m0n1.clouddrive.files.repository.NodeRepository;
import com.d4m0n1.clouddrive.files.web.DownloadUrlResponse;
import com.d4m0n1.clouddrive.files.web.NodeListResponse;
import com.d4m0n1.clouddrive.files.web.NodeResponse;
import com.d4m0n1.clouddrive.files.web.PreviewUrlResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NodeService {

    private static final String NOT_FOUND = "This object no longer exists";

    private final NodeRepository nodes;
    private final UserRepository users;
    private final NodeNames names;
    private final FilesProperties properties;
    private final ObjectStorageAccess objectStorage;
    private final ObjectProvider<StorageProperties> storageProperties;

    public NodeService(
            NodeRepository nodes,
            UserRepository users,
            NodeNames names,
            FilesProperties properties,
            ObjectStorageAccess objectStorage,
            ObjectProvider<StorageProperties> storageProperties) {
        this.nodes = nodes;
        this.users = users;
        this.names = names;
        this.properties = properties;
        this.objectStorage = objectStorage;
        this.storageProperties = storageProperties;
    }

    @Transactional(readOnly = true)
    public NodeResponse getRoot(UUID ownerId) {
        return NodeResponse.from(requireRoot(ownerId));
    }

    @Transactional(readOnly = true)
    public NodeListResponse listChildren(UUID ownerId, UUID folderId) {
        requireOwnedActiveFolder(ownerId, folderId);
        List<NodeResponse> items = nodes.findByOwnerIdAndParentIdAndStatus(ownerId, folderId, NodeStatus.ACTIVE)
                .stream()
                .sorted(Comparator
                        .comparing(Node::getType)
                        .thenComparing(Node::getName, String.CASE_INSENSITIVE_ORDER))
                .map(NodeResponse::from)
                .toList();
        return new NodeListResponse(items);
    }

    @Transactional
    public NodeResponse createFolder(UUID ownerId, UUID parentId, String rawName) {
        lockUser(ownerId);
        Instant now = Instant.now();
        Node parent = requireOwnedActiveFolder(ownerId, parentId);
        ensureRoomInFolder(ownerId, parentId);
        ensureNestingAllowed(ownerId, parent);

        String desiredName = names.normalizeAndValidate(rawName);
        String uniqueName = allocateUniqueName(ownerId, parentId, desiredName, NodeType.FOLDER, null);
        Node folder = nodes.save(Node.folder(Ids.uuidV7(), ownerId, parentId, uniqueName, now));
        return NodeResponse.from(folder);
    }

    @Transactional
    public NodeResponse update(UUID ownerId, UUID nodeId, String rawName, UUID newParentId) {
        if (rawName == null && newParentId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Name or parentId is required");
        }

        lockUser(ownerId);
        Instant now = Instant.now();
        Node node = requireOwnedActiveNode(ownerId, nodeId);
        if (node.isRoot()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Root folder cannot be renamed or moved");
        }

        boolean moving = newParentId != null && !newParentId.equals(node.getParentId());
        if (newParentId != null && newParentId.equals(node.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A folder cannot be moved into itself");
        }

        if (moving) {
            Node targetParent = requireOwnedActiveFolder(ownerId, newParentId);
            if (node.getType() == NodeType.FOLDER) {
                ensureNotMovingIntoDescendant(ownerId, node.getId(), targetParent);
                ensureNestingAllowed(ownerId, targetParent);
            }
            ensureRoomInFolder(ownerId, newParentId);
            node.moveTo(newParentId, now);
        }

        if (rawName != null || moving) {
            String desiredName = rawName != null ? names.normalizeAndValidate(rawName) : node.getName();
            String uniqueName = allocateUniqueName(
                    ownerId, node.getParentId(), desiredName, node.getType(), node.getId());
            if (!uniqueName.equals(node.getName())) {
                node.rename(uniqueName, now);
            }
        }

        return NodeResponse.from(nodes.save(node));
    }

    @Transactional(readOnly = true)
    public DownloadUrlResponse createDownloadUrl(UUID ownerId, UUID nodeId) {
        Node node = requireOwnedActiveNode(ownerId, nodeId);
        if (node.getType() != NodeType.FILE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only files can be downloaded");
        }
        StorageProperties props = storageProperties.getIfAvailable();
        if (props == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Object storage is not configured");
        }
        return new DownloadUrlResponse(objectStorage.require().createDownloadUrl(
                node.getStorageKey(),
                node.getName(),
                props.downloadUrlTtl()));
    }

    @Transactional(readOnly = true)
    public Optional<NodeRef> find(UUID nodeId) {
        return nodes.findById(nodeId).map(NodeRef::from);
    }

    @Transactional(readOnly = true)
    public NodeRef requireActive(UUID nodeId) {
        return find(nodeId)
                .filter(node -> node.status() == NodeStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public List<NodeRef> listActiveChildren(UUID folderId) {
        NodeRef folder = requireActive(folderId);
        if (folder.type() != NodeType.FOLDER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Target is not a folder");
        }
        return nodes.findByOwnerIdAndParentIdAndStatus(folder.ownerId(), folder.id(), NodeStatus.ACTIVE).stream()
                .sorted(Comparator
                        .comparing(Node::getType)
                        .thenComparing(Node::getName, String.CASE_INSENSITIVE_ORDER))
                .map(NodeRef::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UUID> activeAncestorIds(UUID nodeId) {
        Node current = nodes.findById(nodeId)
                .filter(node -> node.getStatus() == NodeStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));
        List<UUID> ids = new ArrayList<>();
        int guard = 0;
        // Root, maxNestingDepth folders under it, and a file in the deepest folder.
        int maxChain = properties.maxNestingDepth() + 2;
        while (current != null && guard++ <= maxChain) {
            ids.add(current.getId());
            if (current.getParentId() == null) {
                break;
            }
            current = nodes.findById(current.getParentId())
                    .filter(node -> node.getStatus() == NodeStatus.ACTIVE)
                    .orElse(null);
        }
        return ids;
    }

    @Transactional(readOnly = true)
    public DownloadUrlResponse downloadActiveFile(UUID nodeId) {
        Node node = nodes.findById(nodeId)
                .filter(found -> found.getStatus() == NodeStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));
        if (node.getType() != NodeType.FILE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only files can be downloaded");
        }
        StorageProperties props = storageProperties.getIfAvailable();
        if (props == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Object storage is not configured");
        }
        return new DownloadUrlResponse(objectStorage.require().createDownloadUrl(
                node.getStorageKey(),
                node.getName(),
                props.downloadUrlTtl()));
    }

    @Transactional(readOnly = true)
    public PreviewUrlResponse createPreviewUrl(UUID ownerId, UUID nodeId) {
        return preview(requireOwnedActiveNode(ownerId, nodeId));
    }

    @Transactional(readOnly = true)
    public PreviewUrlResponse previewActiveFile(UUID nodeId) {
        Node node = nodes.findById(nodeId)
                .filter(found -> found.getStatus() == NodeStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));
        return preview(node);
    }

    private PreviewUrlResponse preview(Node node) {
        if (node.getType() != NodeType.FILE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only files can be previewed");
        }
        PreviewPolicy.Target target = PreviewPolicy.target(
                        node.getContentType(),
                        node.getSizeBytes(),
                        properties.previewTextMaxBytes(),
                        properties.previewImageMaxBytes(),
                        properties.previewPdfMaxBytes())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "This file cannot be previewed"));
        StorageProperties props = storageProperties.getIfAvailable();
        if (props == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Object storage is not configured");
        }
        return new PreviewUrlResponse(objectStorage.require().createPreviewUrl(
                node.getStorageKey(),
                node.getName(),
                target.responseContentType(),
                props.downloadUrlTtl()));
    }

    private User lockUser(UUID ownerId) {
        return users.findByIdForUpdate(ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required"));
    }

    private Node requireRoot(UUID ownerId) {
        return nodes.findByOwnerIdAndParentIdIsNullAndTrashedAtIsNull(ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));
    }

    private Node requireOwnedActiveFolder(UUID ownerId, UUID folderId) {
        Node node = requireOwnedActiveNode(ownerId, folderId);
        if (node.getType() != NodeType.FOLDER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Target is not a folder");
        }
        return node;
    }

    private Node requireOwnedActiveNode(UUID ownerId, UUID nodeId) {
        return nodes.findByIdAndOwnerIdAndStatus(nodeId, ownerId, NodeStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));
    }

    private void ensureRoomInFolder(UUID ownerId, UUID parentId) {
        long count = nodes.countByOwnerIdAndParentIdAndStatus(ownerId, parentId, NodeStatus.ACTIVE);
        if (count >= properties.maxObjectsPerFolder()) {
            throw new ApiException(HttpStatus.CONFLICT, "Folder limit reached");
        }
    }

    private void ensureNestingAllowed(UUID ownerId, Node parent) {
        int depth = depthOf(ownerId, parent);
        if (depth >= properties.maxNestingDepth()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Folder nesting limit reached");
        }
    }

    private int depthOf(UUID ownerId, Node folder) {
        int depth = 0;
        Node current = folder;
        while (current.getParentId() != null) {
            depth++;
            if (depth > properties.maxNestingDepth()) {
                return depth;
            }
            current = requireOwnedActiveFolder(ownerId, current.getParentId());
        }
        return depth;
    }

    private void ensureNotMovingIntoDescendant(UUID ownerId, UUID folderId, Node targetParent) {
        Node current = targetParent;
        while (true) {
            if (current.getId().equals(folderId)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "A folder cannot be moved into its subfolder");
            }
            if (current.getParentId() == null) {
                return;
            }
            current = requireOwnedActiveFolder(ownerId, current.getParentId());
        }
    }

    private String allocateUniqueName(
            UUID ownerId,
            UUID parentId,
            String desiredName,
            NodeType type,
            UUID excludeId) {
        if (isNameFree(ownerId, parentId, desiredName, excludeId)) {
            return desiredName;
        }
        for (int index = 1; index < 10_000; index++) {
            String candidate = names.withConflictIndex(desiredName, type, index);
            if (isNameFree(ownerId, parentId, candidate, excludeId)) {
                return candidate;
            }
        }
        throw new ApiException(HttpStatus.CONFLICT, "Could not allocate a unique name");
    }

    private boolean isNameFree(UUID ownerId, UUID parentId, String name, UUID excludeId) {
        if (excludeId == null) {
            return !nodes.existsByOwnerIdAndParentIdAndStatusAndNameIgnoreCase(
                    ownerId, parentId, NodeStatus.ACTIVE, name);
        }
        return !nodes.existsByOwnerIdAndParentIdAndStatusAndNameIgnoreCaseAndIdNot(
                ownerId, parentId, NodeStatus.ACTIVE, name, excludeId);
    }
}
