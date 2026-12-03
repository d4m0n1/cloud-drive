package com.d4m0n1.clouddrive.files.web;

import com.d4m0n1.clouddrive.auth.security.AuthSupport;
import com.d4m0n1.clouddrive.auth.security.UserPrincipal;
import com.d4m0n1.clouddrive.files.service.TrashService;
import com.d4m0n1.clouddrive.sharing.web.SharedNodes;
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
@RequestMapping("/api/v1/trash")
public class TrashController {

    private final TrashService trash;
    private final SharedNodes sharedNodes;

    public TrashController(TrashService trash, SharedNodes sharedNodes) {
        this.trash = trash;
        this.sharedNodes = sharedNodes;
    }

    @GetMapping
    public TrashListResponse list() {
        UserPrincipal user = AuthSupport.requireUser();
        return trash.list(user.id());
    }

    @PostMapping("/{id}/restore")
    public NodeResponse restore(@PathVariable UUID id) {
        UserPrincipal user = AuthSupport.requireUser();
        return sharedNodes.apply(trash.restore(user.id(), id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePermanently(@PathVariable UUID id) {
        UserPrincipal user = AuthSupport.requireUser();
        trash.deletePermanently(user.id(), id);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void empty() {
        UserPrincipal user = AuthSupport.requireUser();
        trash.empty(user.id());
    }
}
