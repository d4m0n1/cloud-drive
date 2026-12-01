package com.d4m0n1.clouddrive.auth.web;

import jakarta.servlet.http.HttpServletRequest;

public record ClientRequestInfo(String ip, String userAgent) {

    public static ClientRequestInfo from(HttpServletRequest request) {
        String ip = request.getRemoteAddr() == null ? "127.0.0.1" : request.getRemoteAddr();
        String userAgent = request.getHeader("User-Agent");
        if (userAgent == null || userAgent.isBlank()) {
            userAgent = "unknown";
        }
        return new ClientRequestInfo(ip, userAgent);
    }
}
