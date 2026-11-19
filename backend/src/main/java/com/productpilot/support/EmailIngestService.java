package com.productpilot.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.productpilot.common.ApiException;
import com.productpilot.config.AppProperties;
import com.productpilot.customer.CustomerService;
import com.productpilot.domain.Domain.FeedbackSource;
import com.productpilot.domain.Domain.MessageDirection;
import com.productpilot.domain.Domain.SubmitterType;
import com.productpilot.feedback.FeedbackService;
import com.productpilot.persistence.Entities.Project;
import com.productpilot.persistence.Entities.SupportTicket;
import com.productpilot.persistence.Entities.TicketMessage;
import com.productpilot.persistence.ProjectRepository;
import com.productpilot.persistence.TicketMessageRepository;
import com.productpilot.security.CurrentUser;
import com.productpilot.workspace.WorkspaceAccess;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class EmailIngestService {
    private final AppProperties properties;
    private final ObjectMapper mapper;
    private final ProjectRepository projects;
    private final TicketMessageRepository messages;
    private final TicketService tickets;
    private final FeedbackService feedback;
    private final CustomerService customers;
    private final WorkspaceAccess access;

    public EmailIngestService(AppProperties properties, ObjectMapper mapper, ProjectRepository projects,
                              TicketMessageRepository messages, TicketService tickets, FeedbackService feedback,
                              CustomerService customers, WorkspaceAccess access) {
        this.properties = properties;
        this.mapper = mapper;
        this.projects = projects;
        this.messages = messages;
        this.tickets = tickets;
        this.feedback = feedback;
        this.customers = customers;
        this.access = access;
    }

    @Transactional
    public IngestResult ingest(String raw, String signature) {
        if (raw == null || raw.length() > 100_000) {
            throw ApiException.badRequest("payload_too_large", "Email payload is empty or too large.");
        }
        if (!EmailSignature.verify(properties.getEmail().getWebhookSecret(), raw, signature)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "invalid_signature", "Email webhook signature did not match.");
        }
        ParsedEmail email = parse(raw);
        Project project = projects.findByPublicId(email.projectPublicId())
                .orElseThrow(() -> ApiException.notFound("Unknown project."));
        var duplicate = messages.findByWorkspaceIdAndExternalMessageId(project.workspaceId, email.externalMessageId());
        if (duplicate.isPresent()) {
            return new IngestResult(duplicate.get().ticketId, true, false);
        }
        if (email.threadId() != null && !email.threadId().isBlank()) {
            var threaded = messages.findFirstByWorkspaceIdAndThreadId(project.workspaceId, email.threadId());
            if (threaded.isPresent()) {
                SupportTicket ticket = tickets.require(project.workspaceId, threaded.get().ticketId);
                try {
                    tickets.addMessage(ticket, MessageDirection.INBOUND, email.fromEmail(), email.fromName(), email.subject(),
                            email.body(), email.externalMessageId(), email.threadId(), email.receivedAt(), email.attachments());
                } catch (DataIntegrityViolationException ex) {
                    return new IngestResult(ticket.id, true, false);
                }
                return new IngestResult(ticket.id, false, true);
            }
        }
        var customer = customers.findOrCreate(project.workspaceId, email.fromEmail(), email.fromName(), null);
        var item = feedback.create(new FeedbackService.NewFeedback(project.workspaceId, project.id, email.fromName(),
                email.fromEmail(), null, clip(email.subject(), 200), email.body(), null, FeedbackSource.EMAIL,
                SubmitterType.SUPPORT_QUESTION, true, null));
        SupportTicket ticket = tickets.open(project.workspaceId, item.id, customer.id, email.subject(), email.body(),
                item.priority, email.fromEmail(), email.fromName(), null);
        TicketMessage first = messages.findByTicketIdOrderByCreatedAtAsc(ticket.id).get(0);
        first.externalMessageId = email.externalMessageId();
        first.threadId = email.threadId() == null || email.threadId().isBlank() ? email.externalMessageId() : email.threadId();
        first.receivedAt = email.receivedAt();
        first.attachmentMetadata = email.attachments();
        return new IngestResult(ticket.id, false, false);
    }

    @Transactional
    public IngestResult simulate(UUID workspaceId, SimulateRequest request) {
        access.requireMember(workspaceId);
        Project project = projects.findFirstByWorkspaceId(workspaceId).orElseThrow(() -> ApiException.notFound("Project not found."));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("projectPublicId", project.publicId);
        payload.put("externalMessageId", request.externalMessageId());
        payload.put("threadId", request.threadId());
        payload.put("fromEmail", request.fromEmail());
        payload.put("fromName", request.fromName());
        payload.put("subject", request.subject());
        payload.put("body", request.body());
        payload.put("receivedAt", request.receivedAt() == null ? Instant.now().toString() : request.receivedAt());
        payload.put("attachments", request.attachments() == null ? List.of() : request.attachments());
        try {
            String raw = mapper.writeValueAsString(payload);
            return ingest(raw, EmailSignature.sign(properties.getEmail().getWebhookSecret(), raw));
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public ParsedEmail parse(String raw) {
        try {
            JsonNode node = mapper.readTree(raw);
            String projectId = text(node, "projectPublicId");
            if (projectId.isBlank()) projectId = text(node, "projectId");
            String externalId = text(node, "externalMessageId");
            String from = text(node, "fromEmail");
            String subject = text(node, "subject");
            String body = text(node, "body");
            if (projectId.isBlank() || externalId.isBlank() || from.isBlank() || subject.isBlank() || body.isBlank()) {
                throw ApiException.badRequest("validation_error", "Email is missing a project, message id, sender, subject, or body.");
            }
            if (body.length() > 20000) {
                throw ApiException.badRequest("validation_error", "Email body is too long.");
            }
            Instant received = Instant.now();
            if (!text(node, "receivedAt").isBlank()) {
                received = Instant.parse(text(node, "receivedAt"));
            }
            List<Map<String, Object>> attachments = new ArrayList<>();
            node.path("attachments").forEach(item -> {
                Map<String, Object> attachment = new LinkedHashMap<>();
                attachment.put("filename", item.path("filename").asText(""));
                attachment.put("contentType", item.path("contentType").asText(""));
                attachment.put("sizeBytes", item.path("sizeBytes").asLong(0));
                attachments.add(attachment);
            });
            return new ParsedEmail(projectId, externalId, text(node, "threadId"), from, text(node, "fromName"), subject, body, received, attachments);
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw ApiException.badRequest("invalid_email", "Email payload could not be parsed.");
        }
    }

    private static String text(JsonNode node, String field) {
        return node.path(field).asText("").trim();
    }

    private static String clip(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    public record ParsedEmail(String projectPublicId, String externalMessageId, String threadId, String fromEmail,
                              String fromName, String subject, String body, Instant receivedAt, List<Map<String, Object>> attachments) {}
    public record SimulateRequest(String externalMessageId, String threadId, String fromEmail, String fromName,
                                  String subject, String body, String receivedAt, List<Map<String, Object>> attachments) {}
    public record IngestResult(UUID ticketId, boolean duplicate, boolean threaded) {}
}
