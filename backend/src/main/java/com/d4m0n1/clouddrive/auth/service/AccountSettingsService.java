package com.d4m0n1.clouddrive.auth.service;

import com.d4m0n1.clouddrive.auth.domain.EmailToken;
import com.d4m0n1.clouddrive.auth.domain.EmailTokenType;
import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.domain.UserLocale;
import com.d4m0n1.clouddrive.auth.repository.EmailBlacklistRepository;
import com.d4m0n1.clouddrive.auth.repository.EmailTokenRepository;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.auth.web.ChangeEmailRequest;
import com.d4m0n1.clouddrive.auth.web.ChangeLocaleRequest;
import com.d4m0n1.clouddrive.auth.web.ChangeNicknameRequest;
import com.d4m0n1.clouddrive.auth.web.ChangePasswordRequest;
import com.d4m0n1.clouddrive.auth.web.DeleteAccountRequest;
import com.d4m0n1.clouddrive.auth.web.UserResponse;
import com.d4m0n1.clouddrive.common.AppProperties;
import com.d4m0n1.clouddrive.common.TokenProperties;
import com.d4m0n1.clouddrive.common.mail.MailClient;
import com.d4m0n1.clouddrive.common.web.ApiException;
import com.d4m0n1.clouddrive.sharing.service.SharingService;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountSettingsService {

    private static final Logger log = LoggerFactory.getLogger(AccountSettingsService.class);

    private final UserRepository users;
    private final EmailTokenRepository tokens;
    private final EmailBlacklistRepository emailBlacklist;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessions;
    private final AccountDeletionService accountDeletion;
    private final MailClient mailClient;
    private final AppProperties app;
    private final TokenProperties tokenProperties;
    private final SharingService sharing;

    public AccountSettingsService(
            UserRepository users,
            EmailTokenRepository tokens,
            EmailBlacklistRepository emailBlacklist,
            PasswordEncoder passwordEncoder,
            SessionService sessions,
            AccountDeletionService accountDeletion,
            MailClient mailClient,
            AppProperties app,
            TokenProperties tokenProperties,
            SharingService sharing) {
        this.users = users;
        this.tokens = tokens;
        this.emailBlacklist = emailBlacklist;
        this.passwordEncoder = passwordEncoder;
        this.sessions = sessions;
        this.accountDeletion = accountDeletion;
        this.mailClient = mailClient;
        this.app = app;
        this.tokenProperties = tokenProperties;
        this.sharing = sharing;
    }

    @Transactional
    public void requestPasswordChange(UUID userId, ChangePasswordRequest request) {
        User user = requireUser(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid current password");
        }

        String newPassword = request.newPassword();
        if (newPassword.equalsIgnoreCase(user.getEmail()) || newPassword.equalsIgnoreCase(user.getNickname())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password must not match the email or nickname");
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "New password must be different from the current password");
        }

        String rawToken = issueToken(
                user,
                EmailTokenType.PASSWORD_CHANGE,
                null,
                passwordEncoder.encode(newPassword));

        String link = app.publicBaseUrl() + "/confirm#token=" + rawToken;
        sendMail(
                user.getEmail(),
                "Confirm password change",
                """
                        Hello %s,

                        Confirm your Cloud Drive password change by opening this link:
                        %s

                        The link expires in %s minutes.
                        If you did not request this, ignore this email.
                        """.formatted(user.getNickname(), link, tokenProperties.accountActionTtl().toMinutes()));
    }

    @Transactional
    public void confirmPasswordChange(String rawToken, UUID currentSessionId) {
        EmailToken token = requireToken(rawToken, EmailTokenType.PASSWORD_CHANGE);
        User user = requireUser(token.getUserId());
        if (token.getNewPasswordHash() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired confirmation link");
        }

        Instant now = Instant.now();
        user.changePassword(token.getNewPasswordHash(), now);
        tokens.delete(token);

        if (currentSessionId != null) {
            sessions.revokeAllExcept(user.getId(), currentSessionId);
        }
        else {
            sessions.revokeAll(user.getId());
        }
    }

    @Transactional
    public void requestEmailChange(UUID userId, ChangeEmailRequest request) {
        User user = requireUser(userId);
        String newEmail = request.newEmail();

        if (newEmail.equals(user.getEmail())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "New email must be different from the current email");
        }
        if (emailBlacklist.existsByEmail(newEmail)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Registration with this email is not allowed");
        }
        if (users.existsByEmail(newEmail)) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already taken");
        }

        String rawToken = issueToken(user, EmailTokenType.EMAIL_CHANGE, newEmail, null);
        String link = app.publicBaseUrl() + "/confirm#token=" + rawToken;
        sendMail(
                newEmail,
                "Confirm email change",
                """
                        Hello %s,

                        Confirm your new Cloud Drive email by opening this link:
                        %s

                        The link expires in %s minutes.
                        """.formatted(user.getNickname(), link, tokenProperties.accountActionTtl().toMinutes()));
    }

    @Transactional
    public void confirmEmailChange(String rawToken) {
        EmailToken token = requireToken(rawToken, EmailTokenType.EMAIL_CHANGE);
        User user = requireUser(token.getUserId());
        String newEmail = token.getNewEmail();
        if (newEmail == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired confirmation link");
        }
        if (emailBlacklist.existsByEmail(newEmail) || users.existsByEmail(newEmail)) {
            tokens.delete(token);
            throw new ApiException(HttpStatus.CONFLICT, "Email is already taken");
        }

        String oldEmail = user.getEmail();
        Instant now = Instant.now();
        try {
            user.changeEmail(newEmail, now);
            tokens.delete(token);
            sharing.claimEmail(newEmail, user.getId());
            tokens.findByUserIdAndType(user.getId(), EmailTokenType.EMAIL_CONFIRMATION)
                    .ifPresent(tokens::delete);
        }
        catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already taken");
        }

        sendMail(
                oldEmail,
                "Your email was changed",
                """
                        Hello %s,

                        Your Cloud Drive account email was changed to %s.
                        If you did not do this, contact support.
                        """.formatted(user.getNickname(), newEmail));
    }

    @Transactional
    public void requestAccountDeletion(UUID userId, DeleteAccountRequest request) {
        User user = requireUser(userId);
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid password");
        }

        String rawToken = issueToken(user, EmailTokenType.ACCOUNT_DELETION, null, null);
        String link = app.publicBaseUrl() + "/confirm#token=" + rawToken;
        sendMail(
                user.getEmail(),
                "Confirm account deletion",
                """
                        Hello %s,

                        Confirm permanent deletion of your Cloud Drive account by opening this link:
                        %s

                        The link expires in %s minutes.
                        If you did not request this, ignore this email.
                        """.formatted(user.getNickname(), link, tokenProperties.accountActionTtl().toMinutes()));
    }

    @Transactional
    public void confirmAccountDeletion(String rawToken) {
        EmailToken token = requireToken(rawToken, EmailTokenType.ACCOUNT_DELETION);
        UUID userId = token.getUserId();
        tokens.delete(token);
        accountDeletion.deleteAccount(userId);
    }

    @Transactional
    public UserResponse changeNickname(UUID userId, ChangeNicknameRequest request) {
        User user = requireUser(userId);
        String nickname = request.nickname();

        if (nickname.equalsIgnoreCase(user.getNickname())) {
            return UserResponse.from(user);
        }
        if (users.existsByNicknameIgnoreCase(nickname)) {
            throw new ApiException(HttpStatus.CONFLICT, "Nickname is already taken");
        }

        try {
            user.changeNickname(nickname, Instant.now());
        }
        catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "Nickname is already taken");
        }
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse changeLocale(UUID userId, ChangeLocaleRequest request) {
        User user = requireUser(userId);
        UserLocale locale = UserLocale.fromCode(request.locale());
        if (user.getLocale() != locale) {
            user.changeLocale(locale, Instant.now());
        }
        return UserResponse.from(user);
    }

    private String issueToken(User user, EmailTokenType type, String newEmail, String newPasswordHash) {
        String rawToken = SecureTokens.generate();
        byte[] hash = SecureTokens.sha256(rawToken);
        Instant now = Instant.now();
        Instant expiresAt = now.plus(tokenProperties.accountActionTtl());

        EmailToken token = tokens.findByUserIdAndType(user.getId(), type)
                .map(existing -> {
                    existing.replace(hash, expiresAt, now, newEmail, newPasswordHash);
                    return existing;
                })
                .orElseGet(() -> new EmailToken(
                        UUID.randomUUID(),
                        user.getId(),
                        type,
                        hash,
                        expiresAt,
                        now,
                        newEmail,
                        newPasswordHash));
        tokens.save(token);
        return rawToken;
    }

    private EmailToken requireToken(String rawToken, EmailTokenType expectedType) {
        byte[] hash = SecureTokens.sha256(rawToken);
        EmailToken token = tokens.findByTokenHash(hash)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired confirmation link"));

        if (token.getType() != expectedType) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired confirmation link");
        }
        if (!token.getExpiresAt().isAfter(Instant.now())) {
            tokens.delete(token);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired confirmation link");
        }
        return token;
    }

    private User requireUser(UUID userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required"));
    }

    private void sendMail(String to, String subject, String body) {
        try {
            mailClient.send(to, subject, body);
        }
        catch (RuntimeException ex) {
            log.error("Failed to send '{}' email to {}", subject, to, ex);
        }
    }
}
