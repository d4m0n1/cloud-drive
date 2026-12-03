package com.d4m0n1.clouddrive.sharing.web;

import com.d4m0n1.clouddrive.auth.security.AuthSupport;
import com.d4m0n1.clouddrive.auth.security.UserPrincipal;
import com.d4m0n1.clouddrive.sharing.service.SharingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sharing")
public class SharingController {

    private final SharingService sharing;

    public SharingController(SharingService sharing) {
        this.sharing = sharing;
    }

    @GetMapping
    public SharingOverviewResponse overview() {
        UserPrincipal user = AuthSupport.requireUser();
        return sharing.overview(user.id());
    }
}
