package com.d4m0n1.clouddrive.auth.web;

import com.d4m0n1.clouddrive.auth.service.EmailConfirmationService;
import com.d4m0n1.clouddrive.auth.service.RegistrationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final RegistrationService registration;
    private final EmailConfirmationService emailConfirmation;

    public AuthController(RegistrationService registration, EmailConfirmationService emailConfirmation) {
        this.registration = registration;
        this.emailConfirmation = emailConfirmation;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(@Valid @RequestBody RegisterRequest request) {
        return registration.register(request);
    }

    @PostMapping("/confirm-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmEmail(@Valid @RequestBody ConfirmEmailRequest request) {
        emailConfirmation.confirm(request.token());
    }
}
