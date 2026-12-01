package com.productpilot.mcp;

import com.productpilot.common.ApiException;
import com.productpilot.common.RateLimiter;
import com.productpilot.persistence.UserRepository;
import com.productpilot.security.UserPrincipal;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

/**
 * Authenticates requests to the MCP endpoint.
 *
 * <ul>
 *   <li>Only MCP access tokens are accepted here. A normal app login (JWT) is ignored, so an AI assistant can
 *       never act with a user's full session.</li>
 *   <li>MCP tokens are not accepted anywhere else, because the JWT filter cannot parse them.</li>
 *   <li>The verified {@link McpAuth} is stored as a request attribute and passed to tools through the MCP
 *       transport context.</li>
 * </ul>
 *
 * <p>Deliberately not a Spring bean: it is added to the security filter chain explicitly, so Spring Boot does
 * not also register it as a plain servlet filter.
 */
public class McpAuthFilter extends OncePerRequestFilter {
    private final String endpoint;
    private final McpTokenService tokens;
    private final UserRepository users;
    private final RateLimiter rateLimiter;
    private final int requestsPerMinute;

    public McpAuthFilter(String endpoint, McpTokenService tokens, UserRepository users, RateLimiter rateLimiter,
                         int requestsPerMinute) {
        this.endpoint = endpoint;
        this.tokens = tokens;
        this.users = users;
        this.rateLimiter = rateLimiter;
        this.requestsPerMinute = requestsPerMinute;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        boolean mcpPath = path.equals(endpoint) || path.startsWith(endpoint + "/");
        return !mcpPath || HttpMethod.OPTIONS.matches(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // Never let an app login (JWT) reach the MCP endpoint.
        SecurityContextHolder.clearContext();

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        String raw = header != null && header.startsWith("Bearer ") ? header.substring(7).trim() : null;
        Optional<McpAuth> auth = tokens.authenticate(raw);
        if (auth.isEmpty()) {
            reject(response, HttpServletResponse.SC_UNAUTHORIZED, "unauthorized",
                    "A valid ProductPilot MCP access token is required.");
            return;
        }

        try {
            rateLimiter.check("mcp:" + auth.get().tokenId(), requestsPerMinute);
        } catch (ApiException limited) {
            reject(response, 429, "rate_limited", "Too many MCP requests for this token. Try again in a minute.");
            return;
        }

        var user = users.findById(auth.get().userId());
        if (user.isEmpty()) {
            reject(response, HttpServletResponse.SC_UNAUTHORIZED, "unauthorized",
                    "A valid ProductPilot MCP access token is required.");
            return;
        }
        UserPrincipal principal = new UserPrincipal(user.get().id, user.get().email, user.get().fullName);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        request.setAttribute(McpAuth.ATTRIBUTE, auth.get());
        try {
            chain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private static void reject(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        if (status == HttpServletResponse.SC_UNAUTHORIZED) {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer realm=\"productpilot-mcp\"");
        }
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"" + code + "\",\"message\":\"" + message
                + "\",\"fields\":{},\"timestamp\":\"" + Instant.now() + "\"}");
    }
}
