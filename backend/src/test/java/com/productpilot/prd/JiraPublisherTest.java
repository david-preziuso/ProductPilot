package com.productpilot.prd;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.productpilot.common.ApiException;
import com.productpilot.config.AppProperties;
import com.productpilot.domain.Domain.IntegrationProvider;
import com.productpilot.persistence.Entities.GeneratedTicket;
import com.productpilot.persistence.IntegrationConnectionRepository;
import com.productpilot.workspace.WorkspaceAccess;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Exercises the Jira adapter against a local fake Jira server, so no Jira account is needed. */
class JiraPublisherTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final AtomicReference<String> path = new AtomicReference<>();
    private final AtomicReference<String> auth = new AtomicReference<>();
    private final AtomicReference<String> body = new AtomicReference<>();
    private HttpServer server;
    private int status = 201;
    private String response = "{\"id\":\"10042\",\"key\":\"ENG-42\"}";

    @BeforeEach
    void startFakeJira() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            path.set(exchange.getRequestURI().getPath());
            auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopFakeJira() {
        server.stop(0);
    }

    @Test
    void createsAnIssueWithBasicAuthAndAnAdfDescription() throws Exception {
        JiraPublisher.Published published = publisher(true).publish(UUID.randomUUID(), ticket(), "Pat Manager");

        assertEquals("ENG-42", published.key());
        assertEquals(baseUrl() + "/browse/ENG-42", published.url());
        assertFalse(published.demo());
        assertEquals("/rest/api/3/issue", path.get());
        String expected = "Basic " + Base64.getEncoder()
                .encodeToString("pm@example.com:secret-token".getBytes(StandardCharsets.UTF_8));
        assertEquals(expected, auth.get());

        JsonNode fields = mapper.readTree(body.get()).get("fields");
        assertEquals("ENG", fields.at("/project/key").asText());
        assertEquals("Story", fields.at("/issuetype/name").asText());
        assertEquals("Add bulk report export", fields.get("summary").asText());
        assertEquals("productpilot", fields.at("/labels/0").asText());
        JsonNode description = fields.get("description");
        assertEquals("doc", description.get("type").asText());
        assertEquals(1, description.get("version").asInt());
        String text = description.toString();
        assertTrue(text.contains("Acceptance criteria"));
        assertTrue(text.contains("Given several reports"));
        assertTrue(text.contains("approval by Pat Manager"));
        assertFalse(text.contains("\"text\":\"\""), "ADF rejects empty text nodes");
    }

    @Test
    void reportsJiraErrorsWithoutPublishing() {
        status = 400;
        response = "{\"errorMessages\":[],\"errors\":{\"issuetype\":\"Specify a valid issue type\"}}";

        ApiException error = assertThrows(ApiException.class,
                () -> publisher(true).publish(UUID.randomUUID(), ticket(), "Pat Manager"));
        assertTrue(error.getMessage().contains("Nothing was marked published"));
        assertTrue(error.getMessage().contains("issuetype: Specify a valid issue type"));
    }

    @Test
    void staysInDemoModeWithoutCredentials() {
        JiraPublisher.Published published = publisher(false).publish(UUID.randomUUID(), ticket(), "Pat Manager");

        assertTrue(published.demo());
        assertTrue(published.key().startsWith("PP-"));
        assertTrue(published.url().startsWith(JiraPublisher.DEMO_SITE + "/browse/"));
        assertEquals(null, path.get(), "demo mode must not call Jira");
    }

    @Test
    void onlyAcceptsJiraCloudAddresses() {
        assertEquals("https://acme.atlassian.net", JiraPublisher.validateSite("https://acme.atlassian.net/jira/software/"));
        assertEquals("https://acme.atlassian.net", JiraPublisher.validateSite("  https://ACME.atlassian.net  "));
        for (String bad : List.of(
                "http://acme.atlassian.net",
                "https://atlassian.net",
                "https://acme.atlassian.net.evil.com",
                "https://evil.com/?next=acme.atlassian.net",
                "https://acme.atlassian.net:8443",
                "https://user:pass@acme.atlassian.net",
                "https://127.0.0.1",
                "not a url")) {
            assertThrows(ApiException.class, () -> JiraPublisher.validateSite(bad), bad);
        }
    }

    @Test
    void summaryIsSingleLineAndWithinJirasLimit() {
        assertEquals("One two", JiraIssueFormatter.summary("One\r\ntwo"));
        String longTitle = "x".repeat(400);
        assertEquals(JiraIssueFormatter.SUMMARY_LIMIT, JiraIssueFormatter.summary(longTitle).length());
        assertEquals("ProductPilot ticket", JiraIssueFormatter.summary("  "));
    }

    private JiraPublisher publisher(boolean live) {
        AppProperties properties = new AppProperties();
        if (live) {
            // Operator-level config is trusted, so a local fake server is allowed here. Settings entered in the app
            // go through validateSite and must be an atlassian.net address.
            properties.getJira().setBaseUrl(baseUrl());
            properties.getJira().setEmail("pm@example.com");
            properties.getJira().setApiToken("secret-token");
            properties.getJira().setProjectKey("ENG");
            properties.getJira().setIssueType("Story");
        }
        IntegrationConnectionRepository connections = Mockito.mock(IntegrationConnectionRepository.class);
        Mockito.when(connections.findByWorkspaceIdAndProvider(Mockito.any(), Mockito.eq(IntegrationProvider.JIRA)))
                .thenReturn(Optional.empty());
        return new JiraPublisher(properties, connections, Mockito.mock(WorkspaceAccess.class), mapper);
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private static GeneratedTicket ticket() {
        GeneratedTicket ticket = new GeneratedTicket();
        ticket.id = UUID.randomUUID();
        ticket.title = "Add bulk report export";
        ticket.description = "Customers download monthly reports one at a time.\n\n\"Doing them one by one takes the whole morning.\"";
        ticket.requirements = "Select several reports\nDownload them as one ZIP";
        ticket.acceptanceCriteria = "Given several reports are selected\nWhen I click Export\nThen I get one ZIP file";
        ticket.dependencies = "";
        ticket.testCases = "Export 1 report\nExport 20 reports";
        return ticket;
    }
}
