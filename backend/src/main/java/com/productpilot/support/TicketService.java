package com.productpilot.support;

import com.productpilot.audit.AuditService;
import com.productpilot.common.ApiException;
import com.productpilot.domain.Domain.MessageDirection;
import com.productpilot.domain.Domain.PriorityLevel;
import com.productpilot.domain.Domain.TicketStatus;
import com.productpilot.persistence.CustomerRepository;
import com.productpilot.persistence.Entities.Customer;
import com.productpilot.persistence.Entities.SupportTicket;
import com.productpilot.persistence.Entities.TicketMessage;
import com.productpilot.persistence.Entities.TicketNote;
import com.productpilot.persistence.Entities.UserAccount;
import com.productpilot.persistence.SupportTicketRepository;
import com.productpilot.persistence.TicketMessageRepository;
import com.productpilot.persistence.TicketNoteRepository;
import com.productpilot.persistence.UserRepository;
import com.productpilot.security.CurrentUser;
import com.productpilot.workspace.WorkspaceAccess;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class TicketService {
    private final WorkspaceAccess access;
    private final SupportTicketRepository tickets;
    private final TicketMessageRepository messages;
    private final TicketNoteRepository notes;
    private final CustomerRepository customers;
    private final UserRepository users;
    private final AuditService audit;

    public TicketService(WorkspaceAccess access, SupportTicketRepository tickets, TicketMessageRepository messages,
                         TicketNoteRepository notes, CustomerRepository customers, UserRepository users, AuditService audit) {
        this.access = access;
        this.tickets = tickets;
        this.messages = messages;
        this.notes = notes;
        this.customers = customers;
        this.users = users;
        this.audit = audit;
    }

    @Transactional
    public SupportTicket open(UUID workspaceId, UUID feedbackId, UUID customerId, String subject, String body,
                              PriorityLevel priority, String senderEmail, String senderName, UUID actorId) {
        SupportTicket ticket = new SupportTicket();
        ticket.workspaceId = workspaceId;
        ticket.feedbackId = feedbackId;
        ticket.customerId = customerId;
        ticket.subject = clip(subject, 200);
        ticket.status = TicketStatus.OPEN;
        ticket.priority = priority == null ? PriorityLevel.MEDIUM : priority;
        tickets.save(ticket);
        addMessage(ticket, MessageDirection.INBOUND, senderEmail, senderName, subject, body, null, null, null, List.of());
        audit.record(workspaceId, actorId, "TICKET_OPENED", "SUPPORT_TICKET", ticket.id, Map.of("subject", ticket.subject));
        return ticket;
    }

    @Transactional(readOnly = true)
    public List<TicketCard> list(UUID workspaceId) {
        access.requireMember(workspaceId);
        return tickets.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId).stream().map(this::card).toList();
    }

    @Transactional(readOnly = true)
    public TicketDetail detail(UUID workspaceId, UUID ticketId) {
        access.requireMember(workspaceId);
        return toDetail(require(workspaceId, ticketId));
    }

    @Transactional
    public TicketDetail update(UUID workspaceId, UUID ticketId, TicketUpdate update) {
        access.requireMember(workspaceId);
        SupportTicket ticket = require(workspaceId, ticketId);
        if (update.status() != null) {
            ticket.status = update.status();
        }
        if (update.priority() != null) {
            ticket.priority = update.priority();
        }
        if (update.assignedTo() != null) {
            ticket.assignedTo = update.assignedTo();
        }
        if (update.resolutionNotes() != null) {
            ticket.resolutionNotes = update.resolutionNotes();
        }
        audit.record(workspaceId, CurrentUser.get().id(), "TICKET_UPDATED", "SUPPORT_TICKET", ticket.id,
                Map.of("status", ticket.status.name()));
        return toDetail(ticket);
    }

    @Transactional
    public TicketDetail reply(UUID workspaceId, UUID ticketId, String body) {
        access.requireMember(workspaceId);
        if (body == null || body.isBlank()) {
            throw ApiException.badRequest("validation_error", "Write a reply before saving.");
        }
        SupportTicket ticket = require(workspaceId, ticketId);
        Customer customer = customer(ticket.customerId);
        addMessage(ticket, MessageDirection.OUTBOUND, CurrentUser.get().email(), CurrentUser.get().fullName(),
                ticket.subject, body.trim(), null, null, Instant.now(), List.of());
        ticket.status = TicketStatus.WAITING_ON_CUSTOMER;
        audit.record(workspaceId, CurrentUser.get().id(), "TICKET_REPLY", "SUPPORT_TICKET", ticket.id,
                Map.of("delivered", false));
        return toDetail(ticket);
    }

    @Transactional
    public TicketDetail addNote(UUID workspaceId, UUID ticketId, String body) {
        access.requireMember(workspaceId);
        SupportTicket ticket = require(workspaceId, ticketId);
        if (body == null || body.isBlank()) {
            throw ApiException.badRequest("validation_error", "Write a note before saving.");
        }
        TicketNote note = new TicketNote();
        note.ticketId = ticket.id;
        note.authorId = CurrentUser.get().id();
        note.body = body.trim();
        notes.save(note);
        return toDetail(ticket);
    }

    @Transactional
    public TicketMessage addMessage(SupportTicket ticket, MessageDirection direction, String senderEmail, String senderName,
                                    String subject, String body, String externalId, String threadId, Instant receivedAt,
                                    List<Map<String, Object>> attachments) {
        TicketMessage message = new TicketMessage();
        message.workspaceId = ticket.workspaceId;
        message.ticketId = ticket.id;
        message.direction = direction;
        message.senderEmail = senderEmail;
        message.senderName = senderName;
        message.subject = subject;
        message.body = body == null ? "" : body;
        message.externalMessageId = externalId;
        message.threadId = threadId;
        message.receivedAt = receivedAt == null ? Instant.now() : receivedAt;
        message.attachmentMetadata = attachments == null ? new ArrayList<>() : attachments;
        return messages.save(message);
    }

    public SupportTicket require(UUID workspaceId, UUID ticketId) {
        return tickets.findByIdAndWorkspaceId(ticketId, workspaceId).orElseThrow(() -> ApiException.notFound("Ticket not found."));
    }

    private TicketCard card(SupportTicket ticket) {
        Customer customer = customer(ticket.customerId);
        return new TicketCard(ticket.id, ticket.subject, ticket.status.name(), ticket.priority.name(),
                customer == null ? null : customer.name, ticket.feedbackId, ticket.createdAt.toString());
    }

    private TicketDetail toDetail(SupportTicket ticket) {
        Customer customer = customer(ticket.customerId);
        List<MessageView> messageViews = messages.findByTicketIdOrderByCreatedAtAsc(ticket.id).stream()
                .map(message -> new MessageView(message.id, message.direction.name(), message.senderName, message.senderEmail,
                        message.subject, message.body, message.externalMessageId, message.threadId,
                        message.receivedAt == null ? null : message.receivedAt.toString(), message.attachmentMetadata))
                .toList();
        List<NoteView> noteViews = notes.findByTicketIdOrderByCreatedAtAsc(ticket.id).stream()
                .map(note -> new NoteView(note.id, note.body, note.authorId == null ? "System" :
                        users.findById(note.authorId).map(user -> user.fullName).orElse("Teammate"), note.createdAt.toString()))
                .toList();
        return new TicketDetail(ticket.id, ticket.subject, ticket.status.name(), ticket.priority.name(), ticket.feedbackId,
                ticket.customerId, customer == null ? null : customer.name, customer == null ? null : customer.email,
                ticket.assignedTo, assignee(ticket.assignedTo), ticket.resolutionNotes, ticket.createdAt.toString(),
                ticket.updatedAt.toString(), messageViews, noteViews);
    }

    private Customer customer(UUID id) {
        return id == null ? null : customers.findById(id).orElse(null);
    }

    private String assignee(UUID id) {
        if (id == null) return null;
        return users.findById(id).map(user -> user.fullName).orElse(null);
    }

    private static String clip(String value, int max) {
        if (value == null || value.isBlank()) return "Support request";
        String trimmed = value.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }

    public record TicketUpdate(TicketStatus status, PriorityLevel priority, UUID assignedTo, String resolutionNotes) {}
    public record TicketCard(UUID id, String subject, String status, String priority, String customerName, UUID feedbackId, String createdAt) {}
    public record MessageView(UUID id, String direction, String senderName, String senderEmail, String subject, String body,
                              String externalMessageId, String threadId, String receivedAt, List<Map<String, Object>> attachments) {}
    public record NoteView(UUID id, String body, String author, String createdAt) {}
    public record TicketDetail(UUID id, String subject, String status, String priority, UUID feedbackId, UUID customerId,
                               String customerName, String customerEmail, UUID assignedTo, String assignee, String resolutionNotes,
                               String createdAt, String updatedAt, List<MessageView> messages, List<NoteView> notes) {}
}
