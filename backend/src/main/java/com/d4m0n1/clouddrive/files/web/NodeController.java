package com.d4m0n1.clouddrive.files.web;

import com.d4m0n1.clouddrive.auth.security.AuthSupport;
import com.d4m0n1.clouddrive.auth.security.UserPrincipal;
import com.d4m0n1.clouddrive.files.service.NodeService;
import com.d4m0n1.clouddrive.files.service.TrashService;
import com.d4m0n1.clouddrive.sharing.web.SharedNodes;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/nodes")
public class NodeController {

    private final NodeService nodes;
    private final TrashService trash;
    private final SharedNodes sharedNodes;

    public NodeController(NodeService nodes, TrashService trash, SharedNodes sharedNodes) {
        this.nodes = nodes;
        this.trash = trash;
        this.sharedNodes = sharedNodes;
    }

    @GetMapping("/root")
    public NodeResponse root() {
        UserPrincipal user = AuthSupport.requireUser();
        return sharedNodes.apply(nodes.getRoot(user.id()));
    }

    @GetMapping("/{folderId}/children")
    public NodeListResponse children(@PathVariable UUID folderId) {
        UserPrincipal user = AuthSupport.requireUser();
        return sharedNodes.apply(nodes.listChildren(user.id(), folderId));
    }

    @PostMapping("/{parentId}/folders")
    @ResponseStatus(HttpStatus.CREATED)
    public NodeResponse createFolder(
            @PathVariable UUID parentId,
            @Valid @RequestBody CreateFolderRequest request) {
        UserPrincipal user = AuthSupport.requireUser();
        return sharedNodes.apply(nodes.createFolder(user.id(), parentId, request.name()));
    }

    @PatchMapping("/{id}")
    public NodeResponse update(
            @PathVariable UUID id,
            @RequestBody UpdateNodeRequest request) {
        UserPrincipal user = AuthSupport.requireUser();
        return sharedNodes.apply(nodes.update(user.id(), id, request.name(), request.parentId()));
    }

    @GetMapping("/{id}/download")
    public DownloadUrlResponse download(@PathVariable UUID id) {
        UserPrincipal user = AuthSupport.requireUser();
        return nodes.createDownloadUrl(user.id(), id);
    }

    @GetMapping("/{id}/preview")
    public PreviewUrlResponse preview(@PathVariable UUID id) {
        UserPrincipal user = AuthSupport.requireUser();
        return nodes.createPreviewUrl(user.id(), id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        UserPrincipal user = AuthSupport.requireUser();
        trash.moveToTrash(user.id(), id);
    }
}
