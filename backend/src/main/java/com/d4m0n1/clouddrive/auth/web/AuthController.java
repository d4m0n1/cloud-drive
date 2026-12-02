package com.d4m0n1.clouddrive.auth.web;

import com.d4m0n1.clouddrive.auth.security.AuthSupport;
import com.d4m0n1.clouddrive.auth.security.UserPrincipal;
import com.d4m0n1.clouddrive.auth.service.AuthService;
import com.d4m0n1.clouddrive.auth.service.EmailConfirmationService;
import com.d4m0n1.clouddrive.auth.service.PasswordRecoveryService;
import com.d4m0n1.clouddrive.auth.service.RegistrationService;
import com.d4m0n1.clouddrive.auth.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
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
    private final PasswordRecoveryService passwordRecovery;
    private final AuthService auth;
    private final SessionService sessions;

    public AuthController(
            RegistrationService registration,
            EmailConfirmationService emailConfirmation,
            PasswordRecoveryService passwordRecovery,
            AuthService auth,
            SessionService sessions) {
        this.registration = registration;
        this.emailConfirmation = emailConfirmation;
        this.passwordRecovery = passwordRecovery;
        this.auth = auth;
        this.sessions = sessions;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        return registration.register(request, ClientRequestInfo.from(httpRequest), httpResponse);
    }

    @PostMapping("/confirm-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmEmail(@Valid @RequestBody ConfirmEmailRequest request) {
        emailConfirmation.confirm(request.token());
    }

    @PostMapping("/resend-confirmation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resendConfirmation() {
        UserPrincipal user = AuthSupport.requireUser();
        emailConfirmation.resend(user.id());
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request, HttpServletRequest httpRequest) {
        passwordRecovery.forgotPassword(request, ClientRequestInfo.from(httpRequest));
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordRecovery.resetPassword(request);
    }

    @PostMapping("/login")
    public RegisterResponse login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        return auth.login(request, ClientRequestInfo.from(httpRequest), httpResponse);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletResponse httpResponse) {
        UserPrincipal user = AuthSupport.requireUser();
        sessions.logout(user.sessionId(), httpResponse);
    }

    @PostMapping("/logout-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logoutAll(HttpServletResponse httpResponse) {
        UserPrincipal user = AuthSupport.requireUser();
        sessions.logoutAll(user.id(), httpResponse);
    }
}
