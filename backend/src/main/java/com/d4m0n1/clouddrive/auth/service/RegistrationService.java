package com.d4m0n1.clouddrive.auth.service;

import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.EmailBlacklistRepository;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.auth.web.ClientRequestInfo;
import com.d4m0n1.clouddrive.auth.web.RegisterRequest;
import com.d4m0n1.clouddrive.auth.web.RegisterResponse;
import com.d4m0n1.clouddrive.common.QuotaProperties;
import com.d4m0n1.clouddrive.common.RateLimitProperties;
import com.d4m0n1.clouddrive.common.ratelimit.RateLimitService;
import com.d4m0n1.clouddrive.common.web.ApiException;
import com.d4m0n1.clouddrive.files.service.RootFolderService;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistrationService {

    private final UserRepository users;
    private final EmailBlacklistRepository emailBlacklist;
    private final PasswordEncoder passwordEncoder;
    private final QuotaProperties quota;
    private final EmailConfirmationService emailConfirmation;
    private final SessionService sessions;
    private final RateLimitService rateLimits;
    private final RateLimitProperties rateLimitProperties;
    private final RootFolderService rootFolders;

    public RegistrationService(
            UserRepository users,
            EmailBlacklistRepository emailBlacklist,
            PasswordEncoder passwordEncoder,
            QuotaProperties quota,
            EmailConfirmationService emailConfirmation,
            SessionService sessions,
            RateLimitService rateLimits,
            RateLimitProperties rateLimitProperties,
            RootFolderService rootFolders) {
        this.users = users;
        this.emailBlacklist = emailBlacklist;
        this.passwordEncoder = passwordEncoder;
        this.quota = quota;
        this.emailConfirmation = emailConfirmation;
        this.sessions = sessions;
        this.rateLimits = rateLimits;
        this.rateLimitProperties = rateLimitProperties;
        this.rootFolders = rootFolders;
    }

    @Transactional
    public RegisterResponse register(
            RegisterRequest request,
            ClientRequestInfo client,
            HttpServletResponse response) {
        if (rateLimitProperties.enabled()) {
            RateLimitProperties.Registration registration = rateLimitProperties.registration();
            rateLimits.consumeOrThrow(new RateLimitService.Limit(
                    "registration:ip:" + client.ip(),
                    registration.perIp(),
                    registration.ipWindow()));
        }

        String email = request.email();
        String nickname = request.nickname();
        String password = request.password();

        if (password.equalsIgnoreCase(email) || password.equalsIgnoreCase(nickname)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password must not match the email or nickname");
        }
        if (emailBlacklist.existsByEmail(email)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Registration with this email is not allowed");
        }
        if (users.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already taken");
        }
        if (users.existsByNicknameIgnoreCase(nickname)) {
            throw new ApiException(HttpStatus.CONFLICT, "Nickname is already taken");
        }

        Instant now = Instant.now();
        User user = new User(
                UUID.randomUUID(),
                email,
                nickname,
                passwordEncoder.encode(password),
                quota.freeBytes(),
                now);

        try {
            users.saveAndFlush(user);
        }
        catch (DataIntegrityViolationException ex) {
            if (users.existsByEmail(email)) {
                throw new ApiException(HttpStatus.CONFLICT, "Email is already taken");
            }
            if (users.existsByNicknameIgnoreCase(nickname)) {
                throw new ApiException(HttpStatus.CONFLICT, "Nickname is already taken");
            }
            throw ex;
        }

        rootFolders.createForUser(user.getId(), now);
        emailConfirmation.issueAndSend(user);
        sessions.startSession(user, client, response);
        return new RegisterResponse(user.getId(), user.getEmail(), user.getNickname());
    }
}
