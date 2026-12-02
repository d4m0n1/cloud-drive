package com.d4m0n1.clouddrive.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;

class ClientRequestInfoTest {

    @Test
    void usesFirstForwardedForAddress() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn("203.0.113.10, 10.0.0.1");
        when(request.getHeader("User-Agent")).thenReturn("TestAgent");
        when(request.getRemoteAddr()).thenReturn("127.0.0.1");

        ClientRequestInfo info = ClientRequestInfo.from(request);

        assertThat(info.ip()).isEqualTo("203.0.113.10");
        assertThat(info.userAgent()).isEqualTo("TestAgent");
    }

    @Test
    void fallsBackToRemoteAddr() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn(null);
        when(request.getHeader("User-Agent")).thenReturn(null);
        when(request.getRemoteAddr()).thenReturn("192.0.2.5");

        ClientRequestInfo info = ClientRequestInfo.from(request);

        assertThat(info.ip()).isEqualTo("192.0.2.5");
        assertThat(info.userAgent()).isEqualTo("unknown");
    }
}
