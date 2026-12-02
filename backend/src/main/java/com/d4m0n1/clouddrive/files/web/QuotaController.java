package com.d4m0n1.clouddrive.files.web;

import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.auth.security.AuthSupport;
import com.d4m0n1.clouddrive.auth.security.UserPrincipal;
import com.d4m0n1.clouddrive.common.web.ApiException;
import com.d4m0n1.clouddrive.files.service.QuotaService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/quota")
public class QuotaController {

    private final QuotaService quota;
    private final UserRepository users;

    public QuotaController(QuotaService quota, UserRepository users) {
        this.quota = quota;
        this.users = users;
    }

    @GetMapping
    public QuotaResponse getQuota() {
        UserPrincipal principal = AuthSupport.requireUser();
        User user = users.findById(principal.id())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required"));
        return quota.forUser(user);
    }
}
