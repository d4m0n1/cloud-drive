package com.d4m0n1.clouddrive.auth.web;

import com.d4m0n1.clouddrive.auth.security.AuthSupport;
import com.d4m0n1.clouddrive.auth.security.UserPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class MeController {

    @GetMapping("/me")
    public RegisterResponse me() {
        UserPrincipal user = AuthSupport.requireUser();
        return new RegisterResponse(user.id(), user.email(), user.nickname());
    }
}
