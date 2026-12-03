package com.d4m0n1.clouddrive.files.service;

import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.common.FilesProperties;
import com.d4m0n1.clouddrive.common.web.ApiException;
import com.d4m0n1.clouddrive.files.domain.Node;
import com.d4m0n1.clouddrive.files.domain.NodeStatus;
import com.d4m0n1.clouddrive.files.domain.NodeType;
import com.d4m0n1.clouddrive.files.repository.NodeRepository;
import com.d4m0n1.clouddrive.files.web.NodeResponse;
import com.d4m0n1.clouddrive.files.web.TrashItemResponse;
import com.d4m0n1.clouddrive.files.web.TrashListResponse;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TrashService {

    private static final Logger log = LoggerFactory.getLogger(TrashService.class);
    private static final String NOT_FOUND = "This object no longer exists";

    private final NodeRepository nodes;
    private final UserRepository users;
    private final NodeNames names;
    private final FilesProperties properties;
    private final StorageDeletionService storageDeletions;

    public TrashService(
            NodeRepository nodes,
            UserRepository users,
            NodeNames names,
            FilesProperties properties,
            StorageDeletionService storageDeletions) {
        this.nodes = nodes;
        this.users = users;
        this.names = names;
        this.properties = properties;
        this.storageDeletions = storageDeletions;
    }

    @Transactional
    public void moveToTrash(UUID ownerId, UUID nodeId) {
        lockUser(ownerId);
        Instant now = Instant.now();
        Node node = nodes.findByIdAndOwnerIdAndStatus(nodeId, ownerId, NodeStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));
        if (node.isRoot()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Root folder cannot be deleted");
        }

        UUID previousParentId = node.getParentId();
        node.moveToTrash(previousParentId, now);
        for (Node descendant : collectDescendants(ownerId, node)) {
            descendant.markTrashedContents(now);
        }
    }

    @Transactional(readOnly = true)
    public TrashListResponse list(UUID ownerId) {
        List<TrashItemResponse> items = nodes.findByOwnerIdAndTrashedAtIsNotNull(ownerId).stream()
                .sorted(Comparator
                        .comparing(Node::getTrashedAt).reversed()
                        .thenComparing(Node::getName, String.CASE_INSENSITIVE_ORDER))
                .map(node -> TrashItemResponse.from(
                        node,
                        node.getTrashedAt().plus(properties.trashRetention()),
                        originalPath(ownerId, node.getTrashedFromId())))
                .toList();
        return new TrashListResponse(items);
    }

    @Transactional
    public NodeResponse restore(UUID ownerId, UUID nodeId) {
        lockUser(ownerId);
        Instant now = Instant.now();
        Node node = requireTrashRoot(ownerId, nodeId);
        Node target = restoreTarget(ownerId, node.getTrashedFromId());
        ensureRoomInFolder(ownerId, target.getId());
        if (node.getType() == NodeType.FOLDER) {
            ensureNestingAllowed(ownerId, target);
        }

        String uniqueName = allocateUniqueName(ownerId, target.getId(), node.getName(), node.getType(), node.getId());
        node.restoreTo(target.getId(), uniqueName, now);
        for (Node descendant : collectDescendants(ownerId, node)) {
            descendant.markActiveContents(now);
        }
        return NodeResponse.from(node);
    }

    @Transactional
    public void deletePermanently(UUID ownerId, UUID nodeId) {
        Node node = requireTrashRoot(ownerId, nodeId);
        deleteTrashed(ownerId, List.of(node), Instant.now());
    }

    @Transactional
    public void empty(UUID ownerId) {
        List<Node> roots = nodes.findByOwnerIdAndTrashedAtIsNotNull(ownerId);
        deleteTrashed(ownerId, roots, Instant.now());
    }

    @Transactional
    public int purgeExpired(Instant now) {
        Instant cutoff = now.minus(properties.trashRetention());
        Map<UUID, List<Node>> byOwner = new LinkedHashMap<>();
        for (Node node : nodes.findByTrashedAtIsNotNullAndTrashedAtBefore(cutoff)) {
            byOwner.computeIfAbsent(node.getOwnerId(), ignored -> new ArrayList<>()).add(node);
        }

        int deleted = 0;
        for (Map.Entry<UUID, List<Node>> entry : byOwner.entrySet()) {
            deleted += deleteTrashed(entry.getKey(), entry.getValue(), now);
        }
        if (deleted > 0) {
            log.info("Permanently deleted {} expired trash object(s)", deleted);
        }
        return deleted;
    }

    private int deleteTrashed(UUID ownerId, List<Node> roots, Instant now) {
        User user = users.findByIdForUpdate(ownerId).orElse(null);
        if (user == null) {
            return 0;
        }

        int deleted = 0;
        long freedBytes = 0;
        for (Node root : roots) {
            Node current = nodes.findById(root.getId()).orElse(null);
            if (current == null || current.getTrashedAt() == null || !ownerId.equals(current.getOwnerId())) {
                continue;
            }
            List<Node> subtree = collectSubtreeDeepestFirst(ownerId, current);
            for (Node node : subtree) {
                if (node.getType() == NodeType.FILE) {
                    storageDeletions.enqueue(node.getStorageKey(), node.getSizeBytes(), now);
                    freedBytes += node.getSizeBytes();
                }
            }
            nodes.deleteAll(subtree);
            deleted++;
        }
        if (freedBytes > 0) {
            user.freeUsedBytes(freedBytes, now);
        }
        return deleted;
    }

    private String originalPath(UUID ownerId, UUID folderId) {
        List<String> parts = new ArrayList<>();
        UUID currentId = folderId;
        int guard = 0;
        while (currentId != null && guard++ < properties.maxNestingDepth() + 1) {
            Node current = nodes.findById(currentId).orElse(null);
            if (current == null || !ownerId.equals(current.getOwnerId())) {
                break;
            }
            if (!current.getName().isEmpty()) {
                parts.add(current.getName());
            }
            currentId = current.getParentId();
        }
        Collections.reverse(parts);
        return String.join("/", parts);
    }

    private Node restoreTarget(UUID ownerId, UUID trashedFromId) {
        if (trashedFromId != null) {
            Node folder = nodes.findByIdAndOwnerIdAndStatus(trashedFromId, ownerId, NodeStatus.ACTIVE).orElse(null);
            if (folder != null && folder.getType() == NodeType.FOLDER) {
                return folder;
            }
        }
        return nodes.findByOwnerIdAndParentIdIsNullAndTrashedAtIsNull(ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));
    }

    private Node requireTrashRoot(UUID ownerId, UUID nodeId) {
        return nodes.findByIdAndOwnerIdAndTrashedAtIsNotNull(nodeId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));
    }

    private User lockUser(UUID ownerId) {
        return users.findByIdForUpdate(ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required"));
    }

    private List<Node> collectDescendants(UUID ownerId, Node root) {
        List<Node> descendants = new ArrayList<>();
        Queue<Node> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            Node current = queue.remove();
            if (current.getType() != NodeType.FOLDER) {
                continue;
            }
            for (Node child : nodes.findByOwnerIdAndParentId(ownerId, current.getId())) {
                descendants.add(child);
                queue.add(child);
            }
        }
        return descendants;
    }

    private List<Node> collectSubtreeDeepestFirst(UUID ownerId, Node root) {
        record Entry(Node node, int depth) {
        }

        List<Entry> entries = new ArrayList<>();
        Queue<Entry> queue = new ArrayDeque<>();
        queue.add(new Entry(root, 0));
        while (!queue.isEmpty()) {
            Entry current = queue.remove();
            entries.add(current);
            if (current.node().getType() == NodeType.FOLDER) {
                for (Node child : nodes.findByOwnerIdAndParentId(ownerId, current.node().getId())) {
                    queue.add(new Entry(child, current.depth() + 1));
                }
            }
        }
        return entries.stream()
                .sorted(Comparator.comparingInt(Entry::depth).reversed())
                .map(Entry::node)
                .toList();
    }

    private void ensureRoomInFolder(UUID ownerId, UUID parentId) {
        long count = nodes.countByOwnerIdAndParentIdAndStatus(ownerId, parentId, NodeStatus.ACTIVE);
        if (count >= properties.maxObjectsPerFolder()) {
            throw new ApiException(HttpStatus.CONFLICT, "Folder limit reached");
        }
    }

    private void ensureNestingAllowed(UUID ownerId, Node parent) {
        int depth = 0;
        Node current = parent;
        while (current.getParentId() != null) {
            depth++;
            if (depth > properties.maxNestingDepth()) {
                break;
            }
            current = nodes.findByIdAndOwnerIdAndStatus(current.getParentId(), ownerId, NodeStatus.ACTIVE)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));
        }
        if (depth >= properties.maxNestingDepth()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Folder nesting limit reached");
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
        return !nodes.existsByOwnerIdAndParentIdAndStatusAndNameIgnoreCaseAndIdNot(
                ownerId, parentId, NodeStatus.ACTIVE, name, excludeId);
    }
}
