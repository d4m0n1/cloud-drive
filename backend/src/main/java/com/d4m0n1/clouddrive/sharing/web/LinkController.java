package com.d4m0n1.clouddrive.sharing.web;

import com.d4m0n1.clouddrive.auth.security.AuthSupport;
import com.d4m0n1.clouddrive.auth.security.UserPrincipal;
import com.d4m0n1.clouddrive.sharing.service.SharingService;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/nodes/{nodeId}/link")
public class LinkController {

    private final SharingService sharing;

    public LinkController(SharingService sharing) {
        this.sharing = sharing;
    }

    @GetMapping
    public LinkResponse get(@PathVariable UUID nodeId) {
        UserPrincipal user = AuthSupport.requireUser();
        return sharing.getLink(user.id(), nodeId);
    }

    @PostMapping
    public LinkResponse create(@PathVariable UUID nodeId) {
        UserPrincipal user = AuthSupport.requireUser();
        return sharing.createLink(user.id(), nodeId);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID nodeId) {
        UserPrincipal user = AuthSupport.requireUser();
        sharing.deleteLink(user.id(), nodeId);
    }
}
