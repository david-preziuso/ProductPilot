package com.productpilot.support;

import com.productpilot.domain.Domain.PriorityLevel;
import com.productpilot.feedback.FeedbackService;
import com.productpilot.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
public class SupportController {
    private final TicketService tickets;
    private final EmailIngestService email;
    private final FeedbackService feedback;

    public SupportController(TicketService tickets, EmailIngestService email, FeedbackService feedback) {
        this.tickets = tickets;
        this.email = email;
        this.feedback = feedback;
    }

    @GetMapping("/api/workspaces/{workspaceId}/tickets")
    public List<TicketService.TicketCard> list(@PathVariable UUID workspaceId) {
        return tickets.list(workspaceId);
    }

    @PostMapping("/api/workspaces/{workspaceId}/tickets")
    public TicketService.TicketDetail open(@PathVariable UUID workspaceId, @Valid @RequestBody OpenTicket request) {
        var item = feedback.require(workspaceId, request.feedbackId());
        var ticket = tickets.open(workspaceId, item.id, item.customerId, request.subject(), item.body, request.priority(),
                null, null, CurrentUser.get().id());
        return tickets.detail(workspaceId, ticket.id);
    }

    @GetMapping("/api/workspaces/{workspaceId}/tickets/{ticketId}")
    public TicketService.TicketDetail detail(@PathVariable UUID workspaceId, @PathVariable UUID ticketId) {
        return tickets.detail(workspaceId, ticketId);
    }

    @PatchMapping("/api/workspaces/{workspaceId}/tickets/{ticketId}")
    public TicketService.TicketDetail update(@PathVariable UUID workspaceId, @PathVariable UUID ticketId,
                                             @RequestBody TicketService.TicketUpdate update) {
        return tickets.update(workspaceId, ticketId, update);
    }

    @PostMapping("/api/workspaces/{workspaceId}/tickets/{ticketId}/notes")
    public TicketService.TicketDetail note(@PathVariable UUID workspaceId, @PathVariable UUID ticketId, @RequestBody Map<String, String> body) {
        return tickets.addNote(workspaceId, ticketId, body.get("body"));
    }

    @PostMapping("/api/workspaces/{workspaceId}/tickets/{ticketId}/reply")
    public TicketService.TicketDetail reply(@PathVariable UUID workspaceId, @PathVariable UUID ticketId, @RequestBody Map<String, String> body) {
        return tickets.reply(workspaceId, ticketId, body.get("body"));
    }

    @PostMapping("/api/public/email/inbound")
    public EmailIngestService.IngestResult inbound(@RequestBody String raw, @RequestHeader(value = "X-ProductPilot-Signature", required = false) String signature) {
        return email.ingest(raw, signature);
    }

    @PostMapping("/api/workspaces/{workspaceId}/email/simulate")
    public EmailIngestService.IngestResult simulate(@PathVariable UUID workspaceId, @Valid @RequestBody EmailIngestService.SimulateRequest request) {
        return email.simulate(workspaceId, request);
    }

    public record OpenTicket(@NotBlank String subject, UUID feedbackId, PriorityLevel priority) {}
}
