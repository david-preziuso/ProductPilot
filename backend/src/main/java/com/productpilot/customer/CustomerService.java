package com.productpilot.customer;

import com.productpilot.audit.AuditService;
import com.productpilot.common.ApiException;
import com.productpilot.domain.Domain.TicketStatus;
import com.productpilot.persistence.CustomerOrganizationRepository;
import com.productpilot.persistence.CustomerRepository;
import com.productpilot.persistence.Entities.Customer;
import com.productpilot.persistence.Entities.CustomerOrganization;
import com.productpilot.persistence.Entities.Feedback;
import com.productpilot.persistence.Entities.ProductOpportunity;
import com.productpilot.persistence.Entities.SupportTicket;
import com.productpilot.persistence.FeedbackRepository;
import com.productpilot.persistence.OpportunityFeedbackLinkRepository;
import com.productpilot.persistence.ProductOpportunityRepository;
import com.productpilot.persistence.SupportTicketRepository;
import com.productpilot.security.CurrentUser;
import com.productpilot.workspace.WorkspaceAccess;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class CustomerService {
    private final WorkspaceAccess access;
    private final CustomerRepository customers;
    private final CustomerOrganizationRepository organizations;
    private final FeedbackRepository feedback;
    private final SupportTicketRepository tickets;
    private final OpportunityFeedbackLinkRepository opportunityLinks;
    private final ProductOpportunityRepository opportunities;
    private final AuditService audit;

    public CustomerService(WorkspaceAccess access, CustomerRepository customers, CustomerOrganizationRepository organizations,
                           FeedbackRepository feedback, SupportTicketRepository tickets,
                           OpportunityFeedbackLinkRepository opportunityLinks, ProductOpportunityRepository opportunities,
                           AuditService audit) {
        this.access = access;
        this.customers = customers;
        this.organizations = organizations;
        this.feedback = feedback;
        this.tickets = tickets;
        this.opportunityLinks = opportunityLinks;
        this.opportunities = opportunities;
        this.audit = audit;
    }

    @Transactional
    public Customer findOrCreate(UUID workspaceId, String email, String name, String organizationName) {
        String normalized = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
        if (normalized != null && !normalized.isBlank()) {
            var existing = customers.findByWorkspaceIdAndEmailIgnoreCase(workspaceId, normalized);
            if (existing.isPresent()) {
                return existing.get();
            }
        }
        Customer customer = new Customer();
        customer.workspaceId = workspaceId;
        customer.email = normalized == null || normalized.isBlank() ? null : normalized;
        customer.name = (name == null || name.isBlank()) ? "Unknown customer" : name.trim();
        if (organizationName != null && !organizationName.isBlank()) {
            customer.organizationId = organization(workspaceId, organizationName.trim(), domainOf(normalized)).id;
        }
        return customers.save(customer);
    }

    @Transactional(readOnly = true)
    public List<CustomerCard> list(UUID workspaceId, String query) {
        access.requireMember(workspaceId);
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return customers.findByWorkspaceIdOrderByNameAsc(workspaceId).stream()
                .filter(customer -> needle.isBlank()
                        || customer.name.toLowerCase(Locale.ROOT).contains(needle)
                        || (customer.email != null && customer.email.contains(needle)))
                .map(customer -> card(workspaceId, customer))
                .toList();
    }

    @Transactional(readOnly = true)
    public CustomerDetail detail(UUID workspaceId, UUID customerId) {
        access.requireMember(workspaceId);
        Customer customer = customers.findByIdAndWorkspaceId(customerId, workspaceId)
                .orElseThrow(() -> ApiException.notFound("Customer not found."));
        return detailOf(workspaceId, customer);
    }

    public Customer require(UUID workspaceId, UUID customerId) {
        return customers.findByIdAndWorkspaceId(customerId, workspaceId)
                .orElseThrow(() -> ApiException.notFound("Customer not found."));
    }

    public String organizationName(UUID organizationId) {
        if (organizationId == null) {
            return null;
        }
        return organizations.findById(organizationId).map(org -> org.name).orElse(null);
    }

    private CustomerCard card(UUID workspaceId, Customer customer) {
        int feedbackCount = feedback.findByWorkspaceIdAndCustomerId(workspaceId, customer.id).size();
        long openTickets = tickets.findByWorkspaceIdAndCustomerIdOrderByCreatedAtDesc(workspaceId, customer.id).stream()
                .filter(ticket -> ticket.status != TicketStatus.RESOLVED && ticket.status != TicketStatus.CLOSED)
                .count();
        return new CustomerCard(customer.id, customer.name, customer.email, organizationName(customer.organizationId),
                feedbackCount, (int) openTickets);
    }

    private CustomerDetail detailOf(UUID workspaceId, Customer customer) {
        List<FeedbackRef> history = feedback.findByWorkspaceIdAndCustomerId(workspaceId, customer.id).stream()
                .sorted(Comparator.comparing((Feedback item) -> item.createdAt).reversed())
                .map(item -> new FeedbackRef(item.id, item.title, item.category == null ? null : item.category.name(),
                        item.status.name(), item.createdAt.toString()))
                .toList();
        List<TicketRef> ticketRefs = tickets.findByWorkspaceIdAndCustomerIdOrderByCreatedAtDesc(workspaceId, customer.id).stream()
                .map(ticket -> new TicketRef(ticket.id, ticket.subject, ticket.status.name(), ticket.priority.name()))
                .toList();
        List<OpportunityRef> related = relatedOpportunities(workspaceId, customer.id);
        return new CustomerDetail(customer.id, customer.name, customer.email, organizationName(customer.organizationId),
                history, ticketRefs, related);
    }

    private List<OpportunityRef> relatedOpportunities(UUID workspaceId, UUID customerId) {
        List<UUID> feedbackIds = feedback.findByWorkspaceIdAndCustomerId(workspaceId, customerId).stream().map(item -> item.id).toList();
        List<OpportunityRef> related = new ArrayList<>();
        for (ProductOpportunity opportunity : opportunities.findByWorkspaceIdOrderByPriorityScoreDesc(workspaceId)) {
            boolean linked = opportunityLinks.findById_OpportunityId(opportunity.id).stream()
                    .anyMatch(link -> feedbackIds.contains(link.id.feedbackId));
            if (linked) {
                related.add(new OpportunityRef(opportunity.id, opportunity.title, opportunity.status.name()));
            }
        }
        return related;
    }

    private CustomerOrganization organization(UUID workspaceId, String name, String domain) {
        return organizations.findByWorkspaceIdAndNameIgnoreCase(workspaceId, name).orElseGet(() -> {
            CustomerOrganization created = new CustomerOrganization();
            created.workspaceId = workspaceId;
            created.name = name;
            created.domain = domain;
            CustomerOrganization saved = organizations.save(created);
            audit.record(workspaceId, currentActor(), "ORGANIZATION_CREATED", "CUSTOMER_ORGANIZATION", saved.id, java.util.Map.of("name", name));
            return saved;
        });
    }

    private UUID currentActor() {
        try {
            return CurrentUser.get().id();
        } catch (ApiException ex) {
            return null;
        }
    }

    private static String domainOf(String email) {
        if (email == null || !email.contains("@")) {
            return null;
        }
        return email.substring(email.indexOf('@') + 1);
    }

    public record CustomerCard(UUID id, String name, String email, String organization, int feedbackCount, int openTickets) {}
    public record FeedbackRef(UUID id, String title, String category, String status, String createdAt) {}
    public record TicketRef(UUID id, String subject, String status, String priority) {}
    public record OpportunityRef(UUID id, String title, String status) {}
    public record CustomerDetail(UUID id, String name, String email, String organization, List<FeedbackRef> feedback,
                                 List<TicketRef> tickets, List<OpportunityRef> opportunities) {}
}
