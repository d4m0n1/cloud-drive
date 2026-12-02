package com.d4m0n1.clouddrive.files.web;

import com.d4m0n1.clouddrive.auth.security.AuthSupport;
import com.d4m0n1.clouddrive.auth.security.UserPrincipal;
import com.d4m0n1.clouddrive.files.service.UploadService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/uploads")
public class UploadController {

    private final UploadService uploads;

    public UploadController(UploadService uploads) {
        this.uploads = uploads;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InitiateUploadResponse initiate(@Valid @RequestBody InitiateUploadRequest request) {
        UserPrincipal user = AuthSupport.requireUser();
        return uploads.initiate(
                user.id(),
                request.parentId(),
                request.name(),
                request.sizeBytes(),
                request.contentType());
    }

    @PostMapping("/{uploadId}/complete")
    public NodeResponse complete(@PathVariable UUID uploadId) {
        UserPrincipal user = AuthSupport.requireUser();
        return uploads.complete(user.id(), uploadId);
    }

    @DeleteMapping("/{uploadId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void abort(@PathVariable UUID uploadId) {
        UserPrincipal user = AuthSupport.requireUser();
        uploads.abort(user.id(), uploadId);
    }
}
