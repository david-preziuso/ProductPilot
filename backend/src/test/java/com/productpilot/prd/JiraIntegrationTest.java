package com.productpilot.prd;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Settings and approval flow for the Jira integration, in demo mode (no Jira account needed). */
@SpringBootTest
@AutoConfigureMockMvc
class JiraIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    @Test
    void approvedTicketGoesToJiraWhenSelected() throws Exception {
        Session session = register("jira-flow");
        mvc.perform(put(session.path("/integrations/jira"))
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true,\"projectKey\":\"eng\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.mode").value("DEMO"))
                .andExpect(jsonPath("$.projectKey").value("ENG"));

        String ticketId = approvedTicket(session);
        mvc.perform(post(session.path("/generated-tickets/" + ticketId + "/publish"))
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirm\":false}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("approval_required"));
        mvc.perform(post(session.path("/generated-tickets/" + ticketId + "/publish"))
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirm\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.issueTracker").value("JIRA"))
                .andExpect(jsonPath("$.externalIssueKey").value(org.hamcrest.Matchers.startsWith("ENG-")))
                .andExpect(jsonPath("$.externalIssueUrl").value(org.hamcrest.Matchers.startsWith(JiraPublisher.DEMO_SITE)))
                .andExpect(jsonPath("$.demoIssue").value(true))
                .andExpect(jsonPath("$.githubIssueUrl").doesNotExist());
    }

    @Test
    void ticketsStillGoToGithubWhenJiraIsOff() throws Exception {
        Session session = register("jira-off");
        String ticketId = approvedTicket(session);
        mvc.perform(post(session.path("/generated-tickets/" + ticketId + "/publish"))
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirm\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.issueTracker").value("GITHUB"))
                .andExpect(jsonPath("$.externalIssueKey").value(org.hamcrest.Matchers.startsWith("#")))
                .andExpect(jsonPath("$.githubIssueUrl").exists());
    }

    @Test
    void apiTokenIsWriteOnlyAndOnlyJiraCloudAddressesAreAccepted() throws Exception {
        Session session = register("jira-settings");
        mvc.perform(put(session.path("/integrations/jira"))
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true,\"baseUrl\":\"https://evil.example.com\"}"))
                .andExpect(status().isBadRequest());

        String saved = mvc.perform(put(session.path("/integrations/jira"))
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("enabled", true,
                                "baseUrl", "https://acme.atlassian.net/jira/", "email", "pm@example.com",
                                "apiToken", "super-secret-value", "projectKey", "ENG", "issueType", "Task"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("LIVE"))
                .andExpect(jsonPath("$.baseUrl").value("https://acme.atlassian.net"))
                .andExpect(jsonPath("$.hasApiToken").value(true))
                .andReturn().getResponse().getContentAsString();
        assertFalse(saved.contains("super-secret-value"));

        String fetched = mvc.perform(get(session.path("/integrations/jira")).header("Authorization", session.bearer()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertFalse(fetched.contains("super-secret-value"));

        // Leaving the token blank on a later save keeps the stored one.
        mvc.perform(put(session.path("/integrations/jira"))
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":false,\"apiToken\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.hasApiToken").value(true));

        Session other = register("jira-outsider");
        mvc.perform(get(session.path("/integrations/jira")).header("Authorization", other.bearer()))
                .andExpect(status().isNotFound());
    }

    private String approvedTicket(Session session) throws Exception {
        String feedback = mvc.perform(post(session.path("/feedback"))
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("customerName", "Maya Chen",
                                "customerEmail", "maya-" + UUID.randomUUID() + "@example.com",
                                "title", "Export reports", "body", "I wish I could export multiple reports at once.",
                                "productArea", "Reports"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String feedbackId = json.readTree(feedback).get("id").asText();
        String opportunity = mvc.perform(post(session.path("/opportunities"))
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Bulk export\",\"problemStatement\":\"Reports are downloaded one at a time.\",\"feedbackIds\":[\"" + feedbackId + "\"]}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String opportunityId = json.readTree(opportunity).get("id").asText();
        MvcResult generated = mvc.perform(post(session.path("/opportunities/" + opportunityId + "/prd"))
                        .header("Authorization", session.bearer()))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode prd = json.readTree(generated.getResponse().getContentAsString());
        String prdId = prd.get("id").asText();
        ObjectNode content = (ObjectNode) prd.get("content");
        mvc.perform(put(session.path("/prds/" + prdId))
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("content", content, "changeSummary", "Approve", "status", "APPROVED"))))
                .andExpect(status().isOk());
        mvc.perform(post(session.path("/prds/" + prdId + "/tickets")).header("Authorization", session.bearer()))
                .andExpect(status().isCreated());
        String tickets = mvc.perform(get(session.path("/prds/" + prdId + "/tickets")).header("Authorization", session.bearer()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(tickets).get(0).get("id").asText();
    }

    private Session register(String label) throws Exception {
        String address = label + "-" + UUID.randomUUID() + "@example.com";
        MvcResult result = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", address, "password", "Password1",
                                "fullName", "Test User"))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        return new Session(body.get("token").asText(), body.get("workspaces").get(0).get("id").asText());
    }

    private record Session(String token, String workspaceId) {
        String bearer() { return "Bearer " + token; }
        String path(String suffix) { return "/api/workspaces/" + workspaceId + suffix; }
    }
}
