package com.productpilot.prd;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.productpilot.common.ApiException;
import com.productpilot.config.AppProperties;
import com.productpilot.domain.Domain.IntegrationProvider;
import com.productpilot.persistence.Entities.GeneratedTicket;
import com.productpilot.persistence.Entities.IntegrationConnection;
import com.productpilot.persistence.IntegrationConnectionRepository;
import com.productpilot.workspace.WorkspaceAccess;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Publishes approved tickets to Jira Cloud so they land on the team's board.
 *
 * <ul>
 *   <li>Runs only from {@link PrdService#publish}, after a person explicitly approves the ticket. No AI decides
 *       whether to post.</li>
 *   <li>Uses an Atlassian API token (basic auth), which works on every Jira plan including Free.</li>
 *   <li>Without credentials it stays in demo mode and returns a simulated issue key, like the GitHub adapter.</li>
 *   <li>A Jira address entered in Settings must be {@code https://<site>.atlassian.net}, so the server can never
 *       be pointed at another host with the stored token.</li>
 *   <li>The API token is write-only: it is never returned by the API.</li>
 * </ul>
 */
@Service
public class JiraPublisher {
    static final String DEMO_SITE = "https://productpilot-demo.atlassian.net";
    static final List<String> LABELS = List.of("productpilot");
    private static final Pattern PROJECT_KEY = Pattern.compile("^[A-Z][A-Z0-9_]{1,9}$");

    private final AppProperties properties;
    private final IntegrationConnectionRepository connections;
    private final WorkspaceAccess access;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public JiraPublisher(AppProperties properties, IntegrationConnectionRepository connections, WorkspaceAccess access,
                         ObjectMapper mapper) {
        this.properties = properties;
        this.connections = connections;
        this.access = access;
        this.mapper = mapper;
    }

    /** True when approved tickets in this workspace should go to Jira instead of GitHub. */
    @Transactional(readOnly = true)
    public boolean selected(UUID workspaceId) {
        return connections.findByWorkspaceIdAndProvider(workspaceId, IntegrationProvider.JIRA)
                .map(connection -> Boolean.TRUE.equals(config(connection).get("enabled")))
                .orElse(properties.getJira().configured());
    }

    public Published publish(UUID workspaceId, GeneratedTicket ticket, String approvedBy) {
        Credentials credentials = credentials(workspaceId);
        if (!credentials.live()) {
            String key = (credentials.projectKey() == null ? "PP" : credentials.projectKey()) + "-"
                    + (100 + Math.floorMod((ticket.id + ticket.title).hashCode(), 900));
            return new Published(key, DEMO_SITE + "/browse/" + key, true);
        }
        try {
            String body = mapper.writeValueAsString(JiraIssueFormatter.createIssuePayload(mapper, ticket,
                    credentials.projectKey(), credentials.issueType(), LABELS, approvedBy));
            String basic = Base64.getEncoder().encodeToString(
                    (credentials.email() + ":" + credentials.apiToken()).getBytes(StandardCharsets.UTF_8));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(credentials.baseUrl() + "/rest/api/3/issue"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Basic " + basic)
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "jira_error",
                        "Jira did not create the issue. Nothing was marked published." + jiraReason(response.body()));
            }
            String key = mapper.readTree(response.body()).path("key").asText("");
            if (key.isBlank()) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "jira_error",
                        "Jira did not return an issue key. Nothing was marked published.");
            }
            return new Published(key, credentials.baseUrl() + "/browse/" + key, false);
        } catch (ApiException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.BAD_GATEWAY, "jira_error", "Jira did not create the issue. Nothing was marked published.");
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "jira_error", "Jira did not create the issue. Nothing was marked published.");
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> status(UUID workspaceId) {
        access.requireMember(workspaceId);
        Credentials credentials = credentials(workspaceId);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("mode", credentials.live() ? "LIVE" : "DEMO");
        body.put("enabled", selected(workspaceId));
        body.put("baseUrl", credentials.baseUrl() == null ? "" : credentials.baseUrl());
        body.put("email", credentials.email() == null ? "" : credentials.email());
        body.put("projectKey", credentials.projectKey() == null ? "" : credentials.projectKey());
        body.put("issueType", credentials.issueType());
        body.put("hasApiToken", credentials.apiToken() != null);
        body.put("message", !selected(workspaceId)
                ? "Approved tickets go to GitHub. Turn on Jira to send them to your board instead."
                : credentials.live()
                ? "Approved tickets are created in Jira project " + credentials.projectKey() + "."
                : "Jira is selected but not fully connected. Approved tickets get a simulated Jira key.");
        return body;
    }

    @Transactional
    public Map<String, Object> save(UUID workspaceId, SaveRequest request) {
        access.requireOwner(workspaceId);
        IntegrationConnection connection = connections.findByWorkspaceIdAndProvider(workspaceId, IntegrationProvider.JIRA)
                .orElseGet(IntegrationConnection::new);
        connection.workspaceId = workspaceId;
        connection.provider = IntegrationProvider.JIRA;
        Map<String, Object> config = new LinkedHashMap<>(config(connection));

        config.put("enabled", request.enabled());
        if (request.baseUrl() != null && !request.baseUrl().isBlank()) {
            config.put("baseUrl", validateSite(request.baseUrl()));
        }
        if (request.email() != null && !request.email().isBlank()) {
            String email = request.email().trim();
            if (!email.contains("@") || email.length() > 200) {
                throw ApiException.badRequest("validation_error", "Enter the email address of your Atlassian account.");
            }
            config.put("email", email);
        }
        if (request.apiToken() != null && !request.apiToken().isBlank()) {
            config.put("apiToken", request.apiToken().trim());
        }
        if (request.projectKey() != null && !request.projectKey().isBlank()) {
            String key = request.projectKey().trim().toUpperCase(Locale.ROOT);
            if (!PROJECT_KEY.matcher(key).matches()) {
                throw ApiException.badRequest("validation_error", "Use the project key shown in Jira, for example ENG.");
            }
            config.put("projectKey", key);
        }
        if (request.issueType() != null && !request.issueType().isBlank()) {
            String type = request.issueType().trim();
            if (type.length() > 60) {
                throw ApiException.badRequest("validation_error", "Issue type is too long.");
            }
            config.put("issueType", type);
        }

        connection.config = config;
        boolean live = credentials(config).live();
        connection.demoMode = !live;
        connection.status = live ? "CONNECTED" : "DEMO";
        connections.save(connection);
        return status(workspaceId);
    }

    /** Only Jira Cloud sites are allowed, so a stored token can never be sent to an arbitrary host. */
    static String validateSite(String raw) {
        String trimmed = raw.trim();
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("validation_error", "Use your Jira Cloud address, for example https://acme.atlassian.net.");
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        boolean ok = "https".equalsIgnoreCase(uri.getScheme())
                && host.endsWith(".atlassian.net")
                && host.length() > ".atlassian.net".length()
                && uri.getPort() == -1
                && uri.getUserInfo() == null;
        if (!ok) {
            throw ApiException.badRequest("validation_error", "Use your Jira Cloud address, for example https://acme.atlassian.net.");
        }
        return "https://" + host;
    }

    private String jiraReason(String body) {
        try {
            JsonNode node = mapper.readTree(body);
            List<String> parts = new ArrayList<>();
            node.path("errorMessages").forEach(message -> parts.add(message.asText()));
            node.path("errors").fields().forEachRemaining(entry -> parts.add(entry.getKey() + ": " + entry.getValue().asText()));
            if (parts.isEmpty()) {
                return "";
            }
            String reason = " Jira said: " + String.join("; ", parts);
            return reason.length() > 300 ? reason.substring(0, 300) + "…" : reason;
        } catch (Exception ex) {
            return "";
        }
    }

    private Credentials credentials(UUID workspaceId) {
        return connections.findByWorkspaceIdAndProvider(workspaceId, IntegrationProvider.JIRA)
                .map(connection -> credentials(config(connection)))
                .orElseGet(() -> {
                    AppProperties.Jira env = properties.getJira();
                    return new Credentials(blankToNull(stripSlash(env.getBaseUrl())), blankToNull(env.getEmail()),
                            blankToNull(env.getApiToken()), blankToNull(env.getProjectKey()),
                            env.getIssueType() == null || env.getIssueType().isBlank() ? "Task" : env.getIssueType());
                });
    }

    private static Credentials credentials(Map<String, Object> config) {
        return new Credentials(text(config, "baseUrl"), text(config, "email"), text(config, "apiToken"),
                text(config, "projectKey"), text(config, "issueType") == null ? "Task" : text(config, "issueType"));
    }

    private static Map<String, Object> config(IntegrationConnection connection) {
        return connection.config == null ? Map.of() : connection.config;
    }

    private static String text(Map<String, Object> config, String key) {
        Object value = config.get(key);
        return value instanceof String text && !text.isBlank() ? text : null;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String stripSlash(String value) {
        return value == null ? null : value.replaceAll("/+$", "");
    }

    public record Published(String key, String url, boolean demo) {}
    public record SaveRequest(boolean enabled, String baseUrl, String email, String apiToken, String projectKey,
                              String issueType) {}
    record Credentials(String baseUrl, String email, String apiToken, String projectKey, String issueType) {
        boolean live() {
            return baseUrl != null && email != null && apiToken != null && projectKey != null;
        }
    }
}
