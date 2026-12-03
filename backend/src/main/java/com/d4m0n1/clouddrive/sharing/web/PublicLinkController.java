package com.d4m0n1.clouddrive.sharing.web;

import com.d4m0n1.clouddrive.files.web.DownloadUrlResponse;
import com.d4m0n1.clouddrive.files.web.NodeListResponse;
import com.d4m0n1.clouddrive.files.web.NodeResponse;
import com.d4m0n1.clouddrive.files.web.PreviewUrlResponse;
import com.d4m0n1.clouddrive.sharing.service.SharedAccessService;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/s/{token}")
public class PublicLinkController {

    private final SharedAccessService access;

    public PublicLinkController(SharedAccessService access) {
        this.access = access;
    }

    @GetMapping
    public NodeResponse root(@PathVariable String token) {
        return access.publicRoot(token);
    }

    @GetMapping("/nodes/{nodeId}")
    public NodeResponse node(@PathVariable String token, @PathVariable UUID nodeId) {
        return access.publicNode(token, nodeId);
    }

    @GetMapping("/nodes/{nodeId}/children")
    public NodeListResponse children(@PathVariable String token, @PathVariable UUID nodeId) {
        return access.publicChildren(token, nodeId);
    }

    @GetMapping("/nodes/{nodeId}/download")
    public DownloadUrlResponse download(@PathVariable String token, @PathVariable UUID nodeId) {
        return access.publicDownload(token, nodeId);
    }

    @GetMapping("/nodes/{nodeId}/preview")
    public PreviewUrlResponse preview(@PathVariable String token, @PathVariable UUID nodeId) {
        return access.publicPreview(token, nodeId);
    }
}
