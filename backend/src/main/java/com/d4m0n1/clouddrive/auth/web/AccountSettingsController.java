package com.d4m0n1.clouddrive.auth.web;

import com.d4m0n1.clouddrive.auth.security.AuthSupport;
import com.d4m0n1.clouddrive.auth.security.UserPrincipal;
import com.d4m0n1.clouddrive.auth.service.AccountSettingsService;
import jakarta.validation.Valid;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AccountSettingsController {

    private final AccountSettingsService settings;

    public AccountSettingsController(AccountSettingsService settings) {
        this.settings = settings;
    }

    @PostMapping("/change-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        UserPrincipal user = AuthSupport.requireUser();
        settings.requestPasswordChange(user.id(), request);
    }

    @PostMapping("/confirm-password-change")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmPasswordChange(@Valid @RequestBody TokenConfirmRequest request) {
        settings.confirmPasswordChange(request.token(), currentSessionId().orElse(null));
    }

    @PostMapping("/change-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeEmail(@Valid @RequestBody ChangeEmailRequest request) {
        UserPrincipal user = AuthSupport.requireUser();
        settings.requestEmailChange(user.id(), request);
    }

    @PostMapping("/confirm-email-change")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmEmailChange(@Valid @RequestBody TokenConfirmRequest request) {
        settings.confirmEmailChange(request.token());
    }

    @PostMapping("/delete-account")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@Valid @RequestBody DeleteAccountRequest request) {
        UserPrincipal user = AuthSupport.requireUser();
        settings.requestAccountDeletion(user.id(), request);
    }

    @PostMapping("/confirm-account-deletion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmAccountDeletion(@Valid @RequestBody TokenConfirmRequest request) {
        settings.confirmAccountDeletion(request.token());
    }

    @PatchMapping("/nickname")
    public UserResponse changeNickname(@Valid @RequestBody ChangeNicknameRequest request) {
        UserPrincipal user = AuthSupport.requireUser();
        return settings.changeNickname(user.id(), request);
    }

    @PatchMapping("/locale")
    public UserResponse changeLocale(@Valid @RequestBody ChangeLocaleRequest request) {
        UserPrincipal user = AuthSupport.requireUser();
        return settings.changeLocale(user.id(), request);
    }

    private static Optional<UUID> currentSessionId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return Optional.of(principal.sessionId());
        }
        return Optional.empty();
    }
}
