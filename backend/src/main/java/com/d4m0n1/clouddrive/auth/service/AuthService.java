package com.d4m0n1.clouddrive.auth.service;

import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.auth.web.ClientRequestInfo;
import com.d4m0n1.clouddrive.auth.web.LoginRequest;
import com.d4m0n1.clouddrive.auth.web.RegisterResponse;
import com.d4m0n1.clouddrive.common.RateLimitProperties;
import com.d4m0n1.clouddrive.common.ratelimit.LoginBackoffService;
import com.d4m0n1.clouddrive.common.ratelimit.RateLimitService;
import com.d4m0n1.clouddrive.common.web.ApiException;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessions;
    private final RateLimitService rateLimits;
    private final RateLimitProperties rateLimitProperties;
    private final LoginBackoffService loginBackoff;

    public AuthService(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            SessionService sessions,
            RateLimitService rateLimits,
            RateLimitProperties rateLimitProperties,
            LoginBackoffService loginBackoff) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.sessions = sessions;
        this.rateLimits = rateLimits;
        this.rateLimitProperties = rateLimitProperties;
        this.loginBackoff = loginBackoff;
    }

    @Transactional
    public RegisterResponse login(LoginRequest request, ClientRequestInfo client, HttpServletResponse response) {
        if (rateLimitProperties.enabled()) {
            RateLimitProperties.SignIn signIn = rateLimitProperties.signIn();
            rateLimits.consumeOrThrow(new RateLimitService.Limit(
                    "sign-in:ip:" + client.ip(),
                    signIn.perIp(),
                    signIn.ipWindow()));
        }

        String login = request.login().trim();
        Optional<User> found = users.findByEmail(login.toLowerCase(Locale.ROOT))
                .or(() -> users.findByNicknameIgnoreCase(login));

        if (found.isPresent() && rateLimitProperties.enabled()) {
            loginBackoff.checkOrThrow(found.get().getId());
        }

        if (found.isEmpty() || !passwordEncoder.matches(request.password(), found.get().getPasswordHash())) {
            if (found.isPresent() && rateLimitProperties.enabled()) {
                loginBackoff.recordFailure(found.get().getId());
            }
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid login or password");
        }

        User user = found.get();
        if (rateLimitProperties.enabled()) {
            loginBackoff.reset(user.getId());
        }

        Instant now = Instant.now();
        if (user.isBlocked(now)) {
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Account is blocked");
            problem.setProperty("blockedUntil", user.getBlockedUntil());
            problem.setProperty("blockReason", user.getBlockReason());
            throw new ErrorResponseException(HttpStatus.FORBIDDEN, problem, null);
        }

        sessions.startSession(user, client, response);
        return new RegisterResponse(user.getId(), user.getEmail(), user.getNickname());
    }
}
