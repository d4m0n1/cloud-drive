package com.d4m0n1.clouddrive.auth.service;

import com.d4m0n1.clouddrive.auth.domain.EmailToken;
import com.d4m0n1.clouddrive.auth.domain.EmailTokenType;
import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.EmailTokenRepository;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.common.AppProperties;
import com.d4m0n1.clouddrive.common.RateLimitProperties;
import com.d4m0n1.clouddrive.common.TokenProperties;
import com.d4m0n1.clouddrive.common.mail.MailClient;
import com.d4m0n1.clouddrive.common.ratelimit.RateLimitService;
import com.d4m0n1.clouddrive.common.web.ApiException;
import com.d4m0n1.clouddrive.sharing.service.SharingService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailConfirmationService {

    private static final Logger log = LoggerFactory.getLogger(EmailConfirmationService.class);

    private final EmailTokenRepository tokens;
    private final UserRepository users;
    private final MailClient mailClient;
    private final AppProperties app;
    private final TokenProperties tokenProperties;
    private final RateLimitService rateLimits;
    private final RateLimitProperties rateLimitProperties;
    private final RateLimitProperties.EmailResend resendLimits;
    private final SharingService sharing;

    public EmailConfirmationService(
            EmailTokenRepository tokens,
            UserRepository users,
            MailClient mailClient,
            AppProperties app,
            TokenProperties tokenProperties,
            RateLimitService rateLimits,
            RateLimitProperties rateLimitProperties,
            SharingService sharing) {
        this.tokens = tokens;
        this.users = users;
        this.mailClient = mailClient;
        this.app = app;
        this.tokenProperties = tokenProperties;
        this.rateLimits = rateLimits;
        this.rateLimitProperties = rateLimitProperties;
        this.resendLimits = rateLimitProperties.emailResend();
        this.sharing = sharing;
    }

    @Transactional
    public void issueAndSend(User user) {
        String rawToken = SecureTokens.generate();
        byte[] hash = SecureTokens.sha256(rawToken);
        Instant now = Instant.now();
        Instant expiresAt = now.plus(tokenProperties.emailConfirmationTtl());

        EmailToken token = tokens.findByUserIdAndType(user.getId(), EmailTokenType.EMAIL_CONFIRMATION)
                .map(existing -> {
                    existing.replace(hash, expiresAt, now);
                    return existing;
                })
                .orElseGet(() -> new EmailToken(
                        UUID.randomUUID(),
                        user.getId(),
                        EmailTokenType.EMAIL_CONFIRMATION,
                        hash,
                        expiresAt,
                        now));
        tokens.save(token);

        String link = app.publicBaseUrl() + "/confirm#token=" + rawToken;
        String body = """
                Hello %s,

                Confirm your email for Cloud Drive by opening this link:
                %s

                The link expires in %s hours.
                """.formatted(
                user.getNickname(),
                link,
                tokenProperties.emailConfirmationTtl().toHours());

        try {
            mailClient.send(user.getEmail(), "Confirm your email", body);
        }
        catch (RuntimeException ex) {
            log.error("Failed to send confirmation email to {}", user.getEmail(), ex);
        }
    }

    @Transactional
    public void resend(UUID userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required"));

        if (user.getEmailConfirmedAt() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "Email already confirmed");
        }

        if (rateLimitProperties.enabled()) {
            rateLimits.consumeOrThrow(List.of(
                    new RateLimitService.Limit(
                            "email-resend:minute:" + userId,
                            resendLimits.perMinute(),
                            resendLimits.minuteWindow()),
                    new RateLimitService.Limit(
                            "email-resend:hour:" + userId,
                            resendLimits.perHour(),
                            resendLimits.hourWindow())));
        }

        issueAndSend(user);
    }

    @Transactional
    public void confirm(String rawToken) {
        byte[] hash = SecureTokens.sha256(rawToken);
        EmailToken token = tokens.findByTokenHash(hash)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired confirmation link"));

        if (token.getType() != EmailTokenType.EMAIL_CONFIRMATION) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired confirmation link");
        }

        Instant now = Instant.now();
        if (token.getExpiresAt().isBefore(now)) {
            tokens.delete(token);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired confirmation link");
        }

        User user = users.findById(token.getUserId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired confirmation link"));

        if (user.getEmailConfirmedAt() != null) {
            tokens.delete(token);
            throw new ApiException(HttpStatus.CONFLICT, "Email already confirmed");
        }

        user.confirmEmail(now);
        tokens.delete(token);
        sharing.claimEmail(user.getEmail(), user.getId());
    }
}
