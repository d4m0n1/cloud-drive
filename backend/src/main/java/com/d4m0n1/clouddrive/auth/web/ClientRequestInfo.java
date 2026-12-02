package com.d4m0n1.clouddrive.auth.web;

import jakarta.servlet.http.HttpServletRequest;

public record ClientRequestInfo(String ip, String userAgent) {

    public static ClientRequestInfo from(HttpServletRequest request) {
        String ip = clientIp(request);
        String userAgent = request.getHeader("User-Agent");
        if (userAgent == null || userAgent.isBlank()) {
            userAgent = "unknown";
        }
        return new ClientRequestInfo(ip, userAgent);
    }

    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        String remote = request.getRemoteAddr();
        return remote == null || remote.isBlank() ? "127.0.0.1" : remote;
    }
}
