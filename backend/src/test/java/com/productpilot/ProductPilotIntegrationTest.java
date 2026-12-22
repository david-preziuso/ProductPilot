package com.productpilot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.productpilot.persistence.PrdVersionRepository;
import com.productpilot.support.EmailSignature;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ProductPilotIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired PrdVersionRepository versions;

    @Test
    void registersLogsInAndRejectsABadPassword() throws Exception {
        Session session = register("ada-" + UUID.randomUUID() + "@example.com");
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + session.email + "\",\"password\":\"Password1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + session.email + "\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/workspaces/" + session.workspaceId + "/feedback"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void hidesAnotherWorkspace() throws Exception {
        Session one = register("one-" + UUID.randomUUID() + "@example.com");
        Session two = register("two-" + UUID.randomUUID() + "@example.com");
        mvc.perform(get("/api/workspaces/" + one.workspaceId + "/feedback").header("Authorization", one.bearer()))
                .andExpect(status().isOk());
        mvc.perform(get("/api/workspaces/" + one.workspaceId + "/feedback").header("Authorization", two.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void widgetSubmissionIsValidatedStoredAndClassified() throws Exception {
        Session session = register("widget-" + UUID.randomUUID() + "@example.com");
        mvc.perform(post("/api/public/feedback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(widget(session.projectPublicId, "short")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/public/feedback")
                        .header("Origin", "http://localhost:4200")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(widget(session.projectPublicId, "Please add bulk report downloads for the monthly board pack.").replace("\"companyWebsite\":\"\"", "\"companyWebsite\":\"http://spam.test\"")))
                .andExpect(status().isBadRequest());
        String created = mvc.perform(post("/api/public/feedback")
                        .header("Origin", "http://localhost:4200")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(widget(session.projectPublicId, "Please add bulk report downloads for the monthly board pack.")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.duplicate").value(false))
                .andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("id").asText();
        mvc.perform(get("/api/workspaces/" + session.workspaceId + "/feedback/" + id).header("Authorization", session.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.analysis.provider").value("DEMO"))
                .andExpect(jsonPath("$.analysis.category").value("FEATURE_REQUEST"))
                .andExpect(jsonPath("$.category").value("FEATURE_REQUEST"))
                .andExpect(jsonPath("$.analysis.supportingText").value("Please add bulk report downloads for the monthly board pack."))
                .andExpect(jsonPath("$.tickets").isEmpty());
    }

    @Test
    void widgetSupportQuestionOpensATicket() throws Exception {
        Session session = register("support-" + UUID.randomUUID() + "@example.com");
        String email = "waiting-" + UUID.randomUUID() + "@example.com";
        String payload = widget(session.projectPublicId, "I cannot sign in after the certificate change this morning.")
                .replace("FEATURE_REQUEST", "SUPPORT_QUESTION")
                .replace("maya@lumenhq.com", email);
        String created = mvc.perform(post("/api/public/feedback")
                        .header("Origin", "http://localhost:4200")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("id").asText();
        mvc.perform(get("/api/workspaces/" + session.workspaceId + "/feedback/" + id).header("Authorization", session.bearer()))
                .andExpect(jsonPath("$.tickets.length()").value(1));
        mvc.perform(get("/api/workspaces/" + session.workspaceId + "/customers").header("Authorization", session.bearer()))
                .andExpect(jsonPath("$[?(@.email=='" + email + "')].openTickets").value(1));
    }

    @Test
    void replyIsSavedWithoutSendingEmail() throws Exception {
        Session session = register("reply-" + UUID.randomUUID() + "@example.com");
        String feedbackId = createFeedback(session, "Maya Chen", "maya-" + UUID.randomUUID() + "@lumenhq.com", "SSO is broken", "SSO login fails for admins and they cannot sign in.");
        String ticket = mvc.perform(post("/api/workspaces/" + session.workspaceId + "/tickets")
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"SSO help\",\"feedbackId\":\"" + feedbackId + "\",\"priority\":\"HIGH\"}"))
                .andReturn().getResponse().getContentAsString();
        String ticketId = json.readTree(ticket).get("id").asText();
        mvc.perform(post("/api/workspaces/" + session.workspaceId + "/tickets/" + ticketId + "/reply")
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"Please try the backup login while we rotate the certificate.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING_ON_CUSTOMER"))
                .andExpect(jsonPath("$.messages[?(@.direction=='OUTBOUND')].body").value("Please try the backup login while we rotate the certificate."));
    }

    @Test
    void openTicketCountFollowsTheProductAreaFilter() throws Exception {
        Session session = register("filter-" + UUID.randomUUID() + "@example.com");
        String reports = createFeedback(session, "Maya Chen", "reports-" + UUID.randomUUID() + "@lumenhq.com", "Export is slow", "Downloading every report individually takes too long.");
        String billing = mvc.perform(post("/api/workspaces/" + session.workspaceId + "/feedback")
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerName\":\"Ivan Petrov\",\"customerEmail\":\"billing-" + UUID.randomUUID() + "@clearledger.io\",\"title\":\"Invoice PDF\",\"body\":\"I still cannot download the invoice as a PDF.\",\"productArea\":\"Billing\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String billingId = json.readTree(billing).get("id").asText();
        mvc.perform(post("/api/workspaces/" + session.workspaceId + "/tickets")
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"Export help\",\"feedbackId\":\"" + reports + "\",\"priority\":\"MEDIUM\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/workspaces/" + session.workspaceId + "/tickets")
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"Invoice help\",\"feedbackId\":\"" + billingId + "\",\"priority\":\"MEDIUM\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/workspaces/" + session.workspaceId + "/insights").header("Authorization", session.bearer()))
                .andExpect(jsonPath("$.openTickets").value(2));
        mvc.perform(get("/api/workspaces/" + session.workspaceId + "/insights?productArea=Reports").header("Authorization", session.bearer()))
                .andExpect(jsonPath("$.openTickets").value(1));
        mvc.perform(post("/api/workspaces/" + session.workspaceId + "/feedback")
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerName\":\"Owen Brooks\",\"customerEmail\":\"owen-" + UUID.randomUUID() + "@northwind.io\",\"title\":\"Another export\",\"body\":\"Please add bulk report downloads for the board pack.\",\"productArea\":\"reports\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productArea").value("Reports"));
    }

    @Test
    void supportTicketCanCloseWithoutChangingTheFeedback() throws Exception {
        Session session = register("ticket-" + UUID.randomUUID() + "@example.com");
        String feedbackId = createFeedback(session, "Maya Chen", "maya@lumenhq.com", "SSO is broken", "SSO login fails for admins and they cannot sign in.");
        String ticket = mvc.perform(post("/api/workspaces/" + session.workspaceId + "/tickets")
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"SSO help\",\"feedbackId\":\"" + feedbackId + "\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String ticketId = json.readTree(ticket).get("id").asText();
        mvc.perform(patch("/api/workspaces/" + session.workspaceId + "/tickets/" + ticketId)
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\",\"resolutionNotes\":\"Password login is the temporary path.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolutionNotes").value("Password login is the temporary path."));
        mvc.perform(get("/api/workspaces/" + session.workspaceId + "/feedback/" + feedbackId).header("Authorization", session.bearer()))
                .andExpect(jsonPath("$.status").value("NEW"));
    }

    @Test
    void duplicateEmailIsNotIngestedTwice() throws Exception {
        Session session = register("mail-" + UUID.randomUUID() + "@example.com");
        String body = "{" +
                "\"externalMessageId\":\"msg-100\"," +
                "\"threadId\":\"thread-100\"," +
                "\"fromEmail\":\"maya@lumenhq.com\"," +
                "\"fromName\":\"Maya Chen\"," +
                "\"subject\":\"Export is painful\"," +
                "\"body\":\"Please add bulk report downloads for the board pack.\"," +
                "\"attachments\":[{\"filename\":\"shot.png\",\"contentType\":\"image/png\",\"sizeBytes\":1200}]" +
                "}";
        mvc.perform(post("/api/workspaces/" + session.workspaceId + "/email/simulate")
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicate").value(false));
        mvc.perform(post("/api/workspaces/" + session.workspaceId + "/email/simulate")
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicate").value(true));
        Signed signed = signedPayload(session.projectPublicId);
        mvc.perform(post("/api/public/email/inbound")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-ProductPilot-Signature", "deadbeef")
                        .content(signed.payload()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void groupsFeedbackAndCountsDistinctCustomers() throws Exception {
        Session session = register("group-" + UUID.randomUUID() + "@example.com");
        String first = createFeedback(session, "Maya Chen", "maya@lumenhq.com", "Export reports", "I wish I could export multiple reports at once.");
        String second = createFeedback(session, "Maya Chen", "maya@lumenhq.com", "Still exporting one by one", "Downloading every report individually takes too long.");
        String third = createFeedback(session, "Owen Brooks", "owen@northwind.io", "Bulk downloads", "Please add bulk report downloads for the board.");
        String theme = mvc.perform(post("/api/workspaces/" + session.workspaceId + "/themes")
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Bulk export\",\"feedbackIds\":[\"" + first + "\",\"" + second + "\",\"" + third + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.distinctCustomers").value(2))
                .andReturn().getResponse().getContentAsString();
        assertEquals(3, json.readTree(theme).get("feedbackCount").asInt());
        String opportunity = mvc.perform(post("/api/workspaces/" + session.workspaceId + "/opportunities")
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Bulk export\",\"problemStatement\":\"Customers export reports one at a time.\",\"urgency\":4,\"strategicAlignment\":5,\"effort\":3,\"feedbackIds\":[\"" + first + "\",\"" + second + "\",\"" + third + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distinctCustomers").value(2))
                .andExpect(jsonPath("$.feedbackCount").value(3))
                .andExpect(jsonPath("$.scoreExplanation.missing").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        assertTrue(json.readTree(opportunity).get("priorityScore").asDouble() > 0);
    }

    @Test
    void editsInvalidateApprovalAndOldTicketsStayBlockedAfterReapproval() throws Exception {
        Session session = register("prd-" + UUID.randomUUID() + "@example.com");
        String feedbackId = createFeedback(session, "Maya Chen", "maya@lumenhq.com", "Export reports", "I wish I could export multiple reports at once.");
        String opportunity = mvc.perform(post("/api/workspaces/" + session.workspaceId + "/opportunities")
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Bulk export\",\"problemStatement\":\"Reports are downloaded one at a time.\",\"feedbackIds\":[\"" + feedbackId + "\"]}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String opportunityId = json.readTree(opportunity).get("id").asText();
        MvcResult generated = mvc.perform(post("/api/workspaces/" + session.workspaceId + "/opportunities/" + opportunityId + "/prd")
                        .header("Authorization", session.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentVersion").value(1))
                .andExpect(jsonPath("$.content.evidence[0].verified").value(true))
                .andReturn();
        JsonNode prd = json.readTree(generated.getResponse().getContentAsString());
        String prdId = prd.get("id").asText();
        assertEquals("template", prd.at("/content/solutionOrigin").asText());
        String path = "/api/workspaces/" + session.workspaceId + "/prds/" + prdId;
        var content = (com.fasterxml.jackson.databind.node.ObjectNode) prd.get("content");
        content.put("solutionOrigin", "ai-suggestion");
        mvc.perform(put(path).header("Authorization", session.bearer()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(java.util.Map.of("content", content, "status", "APPROVED"))))
                .andExpect(jsonPath("$.content.solutionOrigin").value("template"));
        String tickets = mvc.perform(post(path + "/tickets").header("Authorization", session.bearer()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$[0].prdVersion").value(2))
                .andReturn().getResponse().getContentAsString();
        String publish = "/api/workspaces/" + session.workspaceId + "/generated-tickets/"
                + json.readTree(tickets).get(0).get("id").asText() + "/publish";
        content.put("proposedSolution", "Only export one report.");
        mvc.perform(put(path).header("Authorization", session.bearer()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(java.util.Map.of("content", content))))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.content.solutionOrigin").value("human"));
        mvc.perform(post(publish).header("Authorization", session.bearer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirm\":true}")).andExpect(status().isBadRequest());
        mvc.perform(put(path).header("Authorization", session.bearer()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(java.util.Map.of("content", content, "status", "APPROVED"))))
                .andExpect(jsonPath("$.currentVersion").value(4));
        mvc.perform(post(publish).header("Authorization", session.bearer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirm\":true}")).andExpect(status().isConflict());
        mvc.perform(post(path + "/tickets").header("Authorization", session.bearer()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$[0].prdVersion").value(4));
        mvc.perform(post("/api/workspaces/" + session.workspaceId + "/opportunities/" + opportunityId + "/prd?regenerate=true")
                        .header("Authorization", session.bearer())).andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void versionsPrdsAndRequiresApprovalBeforeADemoGithubIssue() throws Exception {
        Session session = register("prd-" + UUID.randomUUID() + "@example.com");
        String feedbackId = createFeedback(session, "Maya Chen", "maya@lumenhq.com", "Export reports", "I wish I could export multiple reports at once.");
        String opportunity = mvc.perform(post("/api/workspaces/" + session.workspaceId + "/opportunities")
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Bulk export\",\"problemStatement\":\"Reports are downloaded one at a time.\",\"feedbackIds\":[\"" + feedbackId + "\"]}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String opportunityId = json.readTree(opportunity).get("id").asText();
        MvcResult generated = mvc.perform(post("/api/workspaces/" + session.workspaceId + "/opportunities/" + opportunityId + "/prd")
                        .header("Authorization", session.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentVersion").value(1))
                .andExpect(jsonPath("$.content.evidence[0].verified").value(true))
                .andReturn();
        JsonNode prd = json.readTree(generated.getResponse().getContentAsString());
        String prdId = prd.get("id").asText();
        var content = prd.get("content");
        ((com.fasterxml.jackson.databind.node.ObjectNode) content).put("executiveSummary", "Edited summary for the team.");
        mvc.perform(put("/api/workspaces/" + session.workspaceId + "/prds/" + prdId)
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(java.util.Map.of("content", content, "changeSummary", "Clarified the summary", "status", "APPROVED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentVersion").value(2))
                .andExpect(jsonPath("$.status").value("APPROVED"));
        var history = versions.findByPrdIdOrderByVersionNumberDesc(UUID.fromString(prdId));
        assertEquals(2, history.size());
        assertEquals("Edited summary for the team.", history.get(0).content.get("executiveSummary"));
        assertTrue(!history.get(1).content.get("executiveSummary").equals("Edited summary for the team."));
        mvc.perform(post("/api/workspaces/" + session.workspaceId + "/prds/" + prdId + "/tickets")
                        .header("Authorization", session.bearer()))
                .andExpect(status().isCreated());
        String tickets = mvc.perform(get("/api/workspaces/" + session.workspaceId + "/prds/" + prdId + "/tickets")
                        .header("Authorization", session.bearer()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String ticketId = json.readTree(tickets).get(0).get("id").asText();
        mvc.perform(post("/api/workspaces/" + session.workspaceId + "/generated-tickets/" + ticketId + "/publish")
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirm\":false}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("approval_required"));
        mvc.perform(post("/api/workspaces/" + session.workspaceId + "/generated-tickets/" + ticketId + "/publish")
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirm\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.demoIssue").value(true))
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.githubIssueUrl").exists());
        mvc.perform(post("/api/workspaces/" + session.workspaceId + "/generated-tickets/" + ticketId + "/publish")
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirm\":true}"))
                .andExpect(status().isConflict());
    }

    private Session register(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Password1\",\"fullName\":\"Test User\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        String token = body.get("token").asText();
        String workspaceId = body.get("workspaces").get(0).get("id").asText();
        MvcResult project = mvc.perform(get("/api/workspaces/" + workspaceId + "/project").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        return new Session(email, token, workspaceId, json.readTree(project.getResponse().getContentAsString()).get("publicId").asText());
    }

    private String createFeedback(Session session, String name, String email, String title, String body) throws Exception {
        MvcResult result = mvc.perform(post("/api/workspaces/" + session.workspaceId + "/feedback")
                        .header("Authorization", session.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerName\":\"" + name + "\",\"customerEmail\":\"" + email + "\",\"title\":\"" + title + "\",\"body\":\"" + body + "\",\"productArea\":\"Reports\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    private String widget(String projectId, String description) {
        return "{\"projectId\":\"" + projectId + "\",\"name\":\"Maya Chen\",\"email\":\"maya@lumenhq.com\",\"description\":\"" + description + "\",\"kind\":\"FEATURE_REQUEST\",\"companyWebsite\":\"\"}";
    }

    private Signed signedPayload(String projectId) {
        String payload = "{\"projectPublicId\":\"" + projectId + "\",\"externalMessageId\":\"signed-1\",\"fromEmail\":\"a@b.co\",\"fromName\":\"A\",\"subject\":\"Hello there team\",\"body\":\"This is a signed inbound note.\"}";
        return new Signed(payload, EmailSignature.sign("test-email-webhook-secret", payload));
    }

    private record Session(String email, String token, String workspaceId, String projectPublicId) {
        String bearer() { return "Bearer " + token; }
    }

    private record Signed(String payload, String signature) {}
}
