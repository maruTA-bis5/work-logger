package net.bis5.worklogger.filter;

import java.io.IOException;
import java.util.Set;
import java.util.logging.Logger;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;


@WebFilter("/*")
public class AuthenticateFilter implements Filter {

    private final Set<String> authNotRequiredPaths = Set.of("/login.xhtml", "/error.xhtml");

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        var httpRequest = (HttpServletRequest)request;
        boolean faces = httpRequest.getRequestURI().endsWith(".xhtml");
        boolean facesResource = faces && httpRequest.getRequestURI().contains("jakarta.faces.resource");
        boolean authenticated = httpRequest.getRemoteUser() != null;
        if (faces && !facesResource && !authenticated && !authNotRequiredPaths.contains(httpRequest.getRequestURI())) {
            var httpResponse = (HttpServletResponse)response;
            httpResponse.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            httpResponse.setHeader("Location", "/login.xhtml");
            Logger.getLogger(getClass().getName()).info("redirected!!!");
        } else {
            chain.doFilter(request, response);
        }
    }

    
}
