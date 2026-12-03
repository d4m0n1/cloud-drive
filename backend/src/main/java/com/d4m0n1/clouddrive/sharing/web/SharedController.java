package com.d4m0n1.clouddrive.sharing.web;

import com.d4m0n1.clouddrive.auth.security.AuthSupport;
import com.d4m0n1.clouddrive.auth.security.UserPrincipal;
import com.d4m0n1.clouddrive.files.web.DownloadUrlResponse;
import com.d4m0n1.clouddrive.files.web.NodeListResponse;
import com.d4m0n1.clouddrive.files.web.NodeResponse;
import com.d4m0n1.clouddrive.files.web.PreviewUrlResponse;
import com.d4m0n1.clouddrive.sharing.service.SharedAccessService;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/shared")
public class SharedController {

    private final SharedAccessService access;

    public SharedController(SharedAccessService access) {
        this.access = access;
    }

    @GetMapping
    public SharedListResponse list() {
        UserPrincipal user = AuthSupport.requireUser();
        return access.listShared(user.id());
    }

    @DeleteMapping("/{nodeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable UUID nodeId) {
        UserPrincipal user = AuthSupport.requireUser();
        access.removeShared(user.id(), nodeId);
    }

    @GetMapping("/nodes/{nodeId}")
    public NodeResponse node(@PathVariable UUID nodeId) {
        UserPrincipal user = AuthSupport.requireUser();
        return access.sharedNode(user.id(), nodeId);
    }

    @GetMapping("/nodes/{nodeId}/children")
    public NodeListResponse children(@PathVariable UUID nodeId) {
        UserPrincipal user = AuthSupport.requireUser();
        return access.sharedChildren(user.id(), nodeId);
    }

    @GetMapping("/nodes/{nodeId}/download")
    public DownloadUrlResponse download(@PathVariable UUID nodeId) {
        UserPrincipal user = AuthSupport.requireUser();
        return access.sharedDownload(user.id(), nodeId);
    }

    @GetMapping("/nodes/{nodeId}/preview")
    public PreviewUrlResponse preview(@PathVariable UUID nodeId) {
        UserPrincipal user = AuthSupport.requireUser();
        return access.sharedPreview(user.id(), nodeId);
    }
}
