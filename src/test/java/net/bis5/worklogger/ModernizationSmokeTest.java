package net.bis5.worklogger;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import net.bis5.mattermost.client4.MattermostClient;
import net.bis5.worklogger.filter.AuthenticateFilter;

class ModernizationSmokeTest {

    @Test
    void facesResourceRequestsPassThroughWithoutAuthentication() throws Exception {
        var filter = new AuthenticateFilter();
        var request = mock(HttpServletRequest.class);
        var response = mock(HttpServletResponse.class);
        var chain = mock(FilterChain.class);
        when(request.getRequestURI()).thenReturn("/jakarta.faces.resource/theme.css.xhtml");
        when(request.getRemoteUser()).thenReturn(null);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).setStatus(anyInt());
    }

    @Test
    void unauthenticatedXhtmlRequestIsRejected() throws Exception {
        var filter = new AuthenticateFilter();
        var request = mock(HttpServletRequest.class);
        var response = mock(HttpServletResponse.class);
        var chain = mock(FilterChain.class);
        when(request.getRequestURI()).thenReturn("/index.xhtml");
        when(request.getRemoteUser()).thenReturn(null);

        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void mattermostClientCanBeBuilt() throws Exception {
        try (var client = MattermostClient.builder().url("http://localhost:8065").ignoreUnknownProperties().build()) {
            assertNotNull(client);
        }
    }
}
