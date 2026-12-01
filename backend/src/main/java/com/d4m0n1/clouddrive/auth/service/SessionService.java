package com.d4m0n1.clouddrive.auth.service;

import com.d4m0n1.clouddrive.auth.domain.Session;
import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.SessionRepository;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.auth.security.SessionCookieService;
import com.d4m0n1.clouddrive.auth.security.UserPrincipal;
import com.d4m0n1.clouddrive.auth.web.ClientRequestInfo;
import com.d4m0n1.clouddrive.common.SessionProperties;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionService {

    private final SessionRepository sessions;
    private final UserRepository users;
    private final SessionCookieService cookies;
    private final SessionProperties properties;

    public SessionService(
            SessionRepository sessions,
            UserRepository users,
            SessionCookieService cookies,
            SessionProperties properties) {
        this.sessions = sessions;
        this.users = users;
        this.cookies = cookies;
        this.properties = properties;
    }

    @Transactional
    public void startSession(User user, ClientRequestInfo client, HttpServletResponse response) {
        Instant now = Instant.now();
        String rawToken = SecureTokens.generate();
        String userAgent = trimUserAgent(client.userAgent());
        Instant expiresAt = computeExpiry(now, now);

        Session session = new Session(
                UUID.randomUUID(),
                user.getId(),
                SecureTokens.sha256(rawToken),
                client.ip(),
                userAgent,
                now,
                expiresAt);
        sessions.save(session);
        cookies.write(response, rawToken);
    }

    @Transactional
    public Optional<UserPrincipal> authenticate(String rawToken, ClientRequestInfo client) {
        byte[] hash = SecureTokens.sha256(rawToken);
        Optional<Session> found = sessions.findByTokenHash(hash);
        if (found.isEmpty()) {
            return Optional.empty();
        }

        Session session = found.get();
        Instant now = Instant.now();
        if (!session.getExpiresAt().isAfter(now)) {
            sessions.delete(session);
            return Optional.empty();
        }

        Optional<User> user = users.findById(session.getUserId());
        if (user.isEmpty() || user.get().isBlocked(now)) {
            sessions.delete(session);
            return Optional.empty();
        }

        if (!session.getLastSeenAt().plus(properties.lastSeenThrottle()).isAfter(now)) {
            session.touch(client.ip(), now, computeExpiry(session.getCreatedAt(), now));
        }

        return Optional.of(UserPrincipal.from(user.get(), session.getId()));
    }

    @Transactional
    public void logout(UUID sessionId, HttpServletResponse response) {
        sessions.findById(sessionId).ifPresent(sessions::delete);
        cookies.clear(response);
    }

    @Transactional
    public void logoutAll(UUID userId, HttpServletResponse response) {
        sessions.deleteByUserId(userId);
        cookies.clear(response);
    }

    private Instant computeExpiry(Instant createdAt, Instant lastSeenAt) {
        Instant idleExpiry = lastSeenAt.plus(properties.idleLifetime());
        Instant absoluteExpiry = createdAt.plus(properties.absoluteLifetime());
        return idleExpiry.isBefore(absoluteExpiry) ? idleExpiry : absoluteExpiry;
    }

    private String trimUserAgent(String userAgent) {
        int max = properties.userAgentMaxLength();
        return userAgent.length() <= max ? userAgent : userAgent.substring(0, max);
    }
}
