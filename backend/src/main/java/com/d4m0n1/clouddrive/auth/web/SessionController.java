package com.d4m0n1.clouddrive.auth.web;

import com.d4m0n1.clouddrive.auth.security.AuthSupport;
import com.d4m0n1.clouddrive.auth.security.UserPrincipal;
import com.d4m0n1.clouddrive.auth.service.SessionService;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth/sessions")
public class SessionController {

    private final SessionService sessions;

    public SessionController(SessionService sessions) {
        this.sessions = sessions;
    }

    @GetMapping
    public List<SessionResponse> list() {
        UserPrincipal user = AuthSupport.requireUser();
        return sessions.listSessions(user.id(), user.sessionId());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable UUID id, HttpServletResponse response) {
        UserPrincipal user = AuthSupport.requireUser();
        sessions.revokeSession(user.id(), user.sessionId(), id, response);
    }
}
