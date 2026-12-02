package com.d4m0n1.clouddrive.auth.service;

import com.d4m0n1.clouddrive.auth.domain.EmailToken;
import com.d4m0n1.clouddrive.auth.domain.EmailTokenType;
import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.EmailTokenRepository;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.auth.web.ClientRequestInfo;
import com.d4m0n1.clouddrive.auth.web.ForgotPasswordRequest;
import com.d4m0n1.clouddrive.auth.web.ResetPasswordRequest;
import com.d4m0n1.clouddrive.common.AppProperties;
import com.d4m0n1.clouddrive.common.RateLimitProperties;
import com.d4m0n1.clouddrive.common.TokenProperties;
import com.d4m0n1.clouddrive.common.mail.MailClient;
import com.d4m0n1.clouddrive.common.ratelimit.RateLimitService;
import com.d4m0n1.clouddrive.common.web.ApiException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordRecoveryService {

    private static final Logger log = LoggerFactory.getLogger(PasswordRecoveryService.class);

    private final UserRepository users;
    private final EmailTokenRepository tokens;
    private final MailClient mailClient;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessions;
    private final AppProperties app;
    private final TokenProperties tokenProperties;
    private final RateLimitService rateLimits;
    private final RateLimitProperties rateLimitProperties;
    private final RateLimitProperties.PasswordRecovery recoveryLimits;

    public PasswordRecoveryService(
            UserRepository users,
            EmailTokenRepository tokens,
            MailClient mailClient,
            PasswordEncoder passwordEncoder,
            SessionService sessions,
            AppProperties app,
            TokenProperties tokenProperties,
            RateLimitService rateLimits,
            RateLimitProperties rateLimitProperties) {
        this.users = users;
        this.tokens = tokens;
        this.mailClient = mailClient;
        this.passwordEncoder = passwordEncoder;
        this.sessions = sessions;
        this.app = app;
        this.tokenProperties = tokenProperties;
        this.rateLimits = rateLimits;
        this.rateLimitProperties = rateLimitProperties;
        this.recoveryLimits = rateLimitProperties.passwordRecovery();
    }

    @Transactional
    public void forgotPassword(ForgotPasswordRequest request, ClientRequestInfo client) {
        String email = request.email();
        if (rateLimitProperties.enabled()) {
            rateLimits.consumeOrThrow(List.of(
                    new RateLimitService.Limit(
                            "password-recovery:email:" + email,
                            recoveryLimits.perEmail(),
                            recoveryLimits.window()),
                    new RateLimitService.Limit(
                            "password-recovery:ip:" + client.ip(),
                            recoveryLimits.perIp(),
                            recoveryLimits.window())));
        }

        Optional<User> found = users.findByEmail(email);
        if (found.isEmpty()) {
            return;
        }

        User user = found.get();
        String rawToken = SecureTokens.generate();
        byte[] hash = SecureTokens.sha256(rawToken);
        Instant now = Instant.now();
        Instant expiresAt = now.plus(tokenProperties.passwordResetTtl());

        EmailToken token = tokens.findByUserIdAndType(user.getId(), EmailTokenType.PASSWORD_RESET)
                .map(existing -> {
                    existing.replace(hash, expiresAt, now);
                    return existing;
                })
                .orElseGet(() -> new EmailToken(
                        UUID.randomUUID(),
                        user.getId(),
                        EmailTokenType.PASSWORD_RESET,
                        hash,
                        expiresAt,
                        now));
        tokens.save(token);

        String link = app.publicBaseUrl() + "/reset-password#token=" + rawToken;
        String body = """
                Hello %s,

                Reset your Cloud Drive password by opening this link:
                %s

                The link expires in %s minutes.
                If you did not request a password reset, ignore this email.
                """.formatted(
                user.getNickname(),
                link,
                tokenProperties.passwordResetTtl().toMinutes());

        try {
            mailClient.send(user.getEmail(), "Reset your password", body);
        }
        catch (RuntimeException ex) {
            log.error("Failed to send password reset email to {}", user.getEmail(), ex);
        }
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        byte[] hash = SecureTokens.sha256(request.token());
        EmailToken token = tokens.findByTokenHash(hash)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired reset link"));

        if (token.getType() != EmailTokenType.PASSWORD_RESET) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired reset link");
        }

        Instant now = Instant.now();
        if (!token.getExpiresAt().isAfter(now)) {
            tokens.delete(token);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired reset link");
        }

        User user = users.findById(token.getUserId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired reset link"));

        String newPassword = request.newPassword();
        if (newPassword.equalsIgnoreCase(user.getEmail()) || newPassword.equalsIgnoreCase(user.getNickname())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password must not match the email or nickname");
        }

        user.changePassword(passwordEncoder.encode(newPassword), now);
        tokens.delete(token);
        sessions.revokeAll(user.getId());
    }
}
