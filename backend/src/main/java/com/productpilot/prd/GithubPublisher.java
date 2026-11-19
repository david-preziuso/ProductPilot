package com.productpilot.prd;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.productpilot.common.ApiException;
import com.productpilot.config.AppProperties;
import com.productpilot.domain.Domain.IntegrationProvider;
import com.productpilot.persistence.Entities.GeneratedTicket;
import com.productpilot.persistence.Entities.IntegrationConnection;
import com.productpilot.persistence.IntegrationConnectionRepository;
import com.productpilot.security.JwtService;
import com.productpilot.security.CurrentUser;
import com.productpilot.workspace.WorkspaceAccess;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class GithubPublisher {
    private final AppProperties properties;
    private final IntegrationConnectionRepository connections;
    private final JwtService jwtService;
    private final WorkspaceAccess access;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public GithubPublisher(AppProperties properties, IntegrationConnectionRepository connections, JwtService jwtService,
                           WorkspaceAccess access, ObjectMapper mapper) {
        this.properties = properties;
        this.connections = connections;
        this.jwtService = jwtService;
        this.access = access;
        this.mapper = mapper;
    }

    public Published publish(UUID workspaceId, GeneratedTicket ticket) {
        Credentials credentials = credentials(workspaceId);
        if (!credentials.live()) {
            int number = 1000 + Math.floorMod((ticket.id + ticket.title).hashCode(), 8000);
            return new Published(number, "https://github.com/productpilot-demo/northstar/issues/" + number, true);
        }
        try {
            ObjectNode payload = mapper.createObjectNode();
            payload.put("title", ticket.title);
            payload.put("body", ticket.description + "\n\n## Requirements\n" + ticket.requirements
                    + "\n\n## Acceptance criteria\n" + ticket.acceptanceCriteria
                    + "\n\n## Test cases\n" + ticket.testCases);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.github.com/repos/" + credentials.repo() + "/issues"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + credentials.token())
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "ProductPilot")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload)))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "github_error", "GitHub did not create the issue. Nothing was marked published.");
            }
            JsonNode node = mapper.readTree(response.body());
            return new Published(node.path("number").asInt(), node.path("html_url").asText(), false);
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "github_error", "GitHub did not create the issue. Nothing was marked published.");
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> status(UUID workspaceId) {
        access.requireMember(workspaceId);
        Credentials credentials = credentials(workspaceId);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("mode", credentials.live() ? "LIVE" : "DEMO");
        body.put("repo", credentials.repo() == null ? "productpilot-demo/northstar" : credentials.repo());
        body.put("oauthAvailable", properties.getGithub().oauthConfigured());
        body.put("message", credentials.live()
                ? "Approved issues are created in " + credentials.repo() + "."
                : "GitHub credentials are not connected. Approved issues are simulated and stored locally.");
        return body;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> connect(UUID workspaceId) {
        access.requireOwner(workspaceId);
        if (!properties.getGithub().oauthConfigured()) {
            return Map.of("mode", "DEMO", "authorizeUrl", "",
                    "message", "Set GITHUB_CLIENT_ID and GITHUB_CLIENT_SECRET to start the GitHub OAuth flow. Until then, issue creation stays in demo mode.");
        }
        String state = jwtService.createStateToken(Map.of("workspaceId", workspaceId.toString(), "userId", CurrentUser.get().id().toString(), "purpose", "github"), 10 * 60 * 1000L);
        String url = "https://github.com/login/oauth/authorize?client_id=" + encode(properties.getGithub().getClientId())
                + "&redirect_uri=" + encode(properties.getGithub().getRedirectUri())
                + "&scope=repo&state=" + encode(state);
        return Map.of("mode", "LIVE", "authorizeUrl", url, "message", "Continue on GitHub to authorize issue creation.");
    }

    @Transactional
    public String callback(String code, String state) {
        String frontend = properties.getCorsOrigins().split(",")[0].trim();
        try {
            var claims = jwtService.parse(state);
            if (!"github".equals(claims.get("purpose", String.class))) {
                throw new IllegalArgumentException("state");
            }
            UUID workspaceId = UUID.fromString(claims.get("workspaceId", String.class));
            ObjectNode form = mapper.createObjectNode();
            form.put("client_id", properties.getGithub().getClientId());
            form.put("client_secret", properties.getGithub().getClientSecret());
            form.put("code", code);
            form.put("redirect_uri", properties.getGithub().getRedirectUri());
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://github.com/login/oauth/access_token"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(form)))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            String token = mapper.readTree(response.body()).path("access_token").asText("");
            if (token.isBlank()) {
                return frontend + "/settings?github=error";
            }
            IntegrationConnection connection = connections.findByWorkspaceIdAndProvider(workspaceId, IntegrationProvider.GITHUB)
                    .orElseGet(IntegrationConnection::new);
            connection.workspaceId = workspaceId;
            connection.provider = IntegrationProvider.GITHUB;
            connection.status = "CONNECTED";
            connection.demoMode = false;
            Map<String, Object> config = connection.config == null ? new LinkedHashMap<>() : new LinkedHashMap<>(connection.config);
            config.put("accessToken", token);
            connection.config = config;
            connections.save(connection);
            return frontend + "/settings?github=connected";
        } catch (Exception ex) {
            return frontend + "/settings?github=error";
        }
    }

    @Transactional
    public Map<String, Object> saveRepo(UUID workspaceId, String repo) {
        access.requireOwner(workspaceId);
        if (repo == null || !repo.contains("/")) {
            throw ApiException.badRequest("validation_error", "Use the owner/name form, for example acme/app.");
        }
        IntegrationConnection connection = connections.findByWorkspaceIdAndProvider(workspaceId, IntegrationProvider.GITHUB)
                .orElseGet(IntegrationConnection::new);
        connection.workspaceId = workspaceId;
        connection.provider = IntegrationProvider.GITHUB;
        Map<String, Object> config = connection.config == null ? new LinkedHashMap<>() : new LinkedHashMap<>(connection.config);
        config.put("repo", repo.trim());
        connection.config = config;
        boolean live = config.get("accessToken") != null || properties.getGithub().tokenConfigured();
        connection.demoMode = !live;
        connection.status = live ? "CONNECTED" : "DEMO";
        connections.save(connection);
        return status(workspaceId);
    }

    private Credentials credentials(UUID workspaceId) {
        IntegrationConnection connection = connections.findByWorkspaceIdAndProvider(workspaceId, IntegrationProvider.GITHUB).orElse(null);
        if (connection != null && connection.config != null) {
            Object token = connection.config.get("accessToken");
            Object repo = connection.config.get("repo");
            if (token instanceof String tokenValue && !tokenValue.isBlank() && repo instanceof String repoValue && repoValue.contains("/")) {
                return new Credentials(tokenValue, repoValue, true);
            }
        }
        if (properties.getGithub().tokenConfigured()) {
            return new Credentials(properties.getGithub().getToken(), properties.getGithub().getRepo(), true);
        }
        return new Credentials(null, null, false);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    public record Published(int number, String url, boolean demo) {}
    private record Credentials(String token, String repo, boolean live) {}
}
