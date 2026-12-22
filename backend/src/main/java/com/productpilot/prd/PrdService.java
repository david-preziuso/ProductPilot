package com.productpilot.prd;

import com.productpilot.ai.UntrustedText;
import com.productpilot.audit.AuditService;
import com.productpilot.common.ApiException;
import com.productpilot.customer.CustomerService;
import com.productpilot.domain.Domain.PrdStatus;
import com.productpilot.domain.Domain.TicketDraftStatus;
import com.productpilot.persistence.CustomerRepository;
import com.productpilot.persistence.Entities.Feedback;
import com.productpilot.persistence.Entities.GeneratedTicket;
import com.productpilot.persistence.Entities.PrdVersion;
import com.productpilot.persistence.Entities.ProductOpportunity;
import com.productpilot.persistence.Entities.ProductRequirement;
import com.productpilot.persistence.FeedbackRepository;
import com.productpilot.persistence.GeneratedTicketRepository;
import com.productpilot.persistence.OpportunityFeedbackLinkRepository;
import com.productpilot.persistence.PrdVersionRepository;
import com.productpilot.persistence.ProductOpportunityRepository;
import com.productpilot.persistence.ProductRequirementRepository;
import com.productpilot.security.CurrentUser;
import com.productpilot.workspace.WorkspaceAccess;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PrdService {
    private final WorkspaceAccess access;
    private final ProductOpportunityRepository opportunities;
    private final OpportunityFeedbackLinkRepository links;
    private final FeedbackRepository feedback;
    private final CustomerRepository customers;
    private final CustomerService customerService;
    private final ProductRequirementRepository prds;
    private final PrdVersionRepository versions;
    private final GeneratedTicketRepository tickets;
    private final AuditService audit;
    private final GithubPublisher github;
    private final JiraPublisher jira;

    public PrdService(WorkspaceAccess access, ProductOpportunityRepository opportunities, OpportunityFeedbackLinkRepository links,
                      FeedbackRepository feedback, CustomerRepository customers, CustomerService customerService,
                      ProductRequirementRepository prds, PrdVersionRepository versions, GeneratedTicketRepository tickets,
                      AuditService audit, GithubPublisher github, JiraPublisher jira) {
        this.access = access;
        this.opportunities = opportunities;
        this.links = links;
        this.feedback = feedback;
        this.customers = customers;
        this.customerService = customerService;
        this.prds = prds;
        this.versions = versions;
        this.tickets = tickets;
        this.audit = audit;
        this.github = github;
        this.jira = jira;
    }

    @Transactional
    public PrdView generate(UUID workspaceId, UUID opportunityId, boolean regenerate) {
        access.requireMember(workspaceId);
        ProductOpportunity opportunity = opportunities.findByIdAndWorkspaceId(opportunityId, workspaceId)
                .orElseThrow(() -> ApiException.notFound("Opportunity not found."));
        var existing = prds.findFirstByOpportunityIdOrderByUpdatedAtDesc(opportunityId);
        if (existing.isPresent() && !regenerate) {
            return view(existing.get());
        }
        Map<String, Object> content = PrdComposer.compose(opportunity.title, opportunity.problemStatement, opportunity.description,
                evidence(workspaceId, opportunityId), opportunity.effort, opportunity.strategicAlignment, opportunity.businessImpact);
        ProductRequirement prd = existing.orElseGet(ProductRequirement::new);
        boolean created = prd.id == null;
        prd.workspaceId = workspaceId;
        prd.opportunityId = opportunityId;
        prd.title = opportunity.title;
        prd.status = PrdStatus.DRAFT;
        prd.currentVersion = created ? 1 : prd.currentVersion + 1;
        prd.content = content;
        prd.createdBy = CurrentUser.get().id();
        prds.save(prd);
        saveVersion(prd, created ? "Generated from customer evidence" : "Regenerated from customer evidence");
        audit.record(workspaceId, CurrentUser.get().id(), created ? "PRD_CREATED" : "PRD_REGENERATED", "PRD", prd.id,
                Map.of("version", prd.currentVersion));
        return view(prd);
    }

    @Transactional(readOnly = true)
    public PrdView get(UUID workspaceId, UUID prdId) {
        access.requireMember(workspaceId);
        return view(require(workspaceId, prdId));
    }

    /**
     * Applies section edits from an AI assistant (via MCP) to a PRD that is still a draft. The status is never
     * changed, approved PRDs are refused, and verified customer evidence is preserved by {@link #save}.
     */
    @Transactional
    public PrdView saveAssistantDraft(UUID workspaceId, UUID prdId, Map<String, Object> sections, String changeSummary) {
        access.requireMember(workspaceId);
        ProductRequirement prd = require(workspaceId, prdId);
        if (prd.status != PrdStatus.DRAFT) {
            throw ApiException.conflict("This PRD is already approved. Only a person can change it, in ProductPilot.");
        }
        Map<String, Object> content = new java.util.LinkedHashMap<>(prd.content == null ? Map.of() : prd.content);
        content.putAll(sections);
        content.put("lastDraftedBy", "ai-assistant-via-mcp");
        return saveRevision(workspaceId, prd, content, changeSummary, null, "assistant");
    }

    @Transactional
    public PrdView save(UUID workspaceId, UUID prdId, Map<String, Object> content, String changeSummary, PrdStatus status) {
        access.requireMember(workspaceId);
        ProductRequirement prd = require(workspaceId, prdId);
        return saveRevision(workspaceId, prd, content, changeSummary, status, "human");
    }

    private PrdView saveRevision(UUID workspaceId, ProductRequirement prd, Map<String, Object> content,
                                 String changeSummary, PrdStatus status, String editor) {
        UUID prdId = prd.id;
        if (content == null || content.isEmpty()) {
            throw ApiException.badRequest("validation_error", "PRD content is required.");
        }
        content = new LinkedHashMap<>(content);
        preserveEvidence(prd, content);
        boolean changed = !java.util.Objects.equals(prd.content.get("proposedSolution"), content.get("proposedSolution"));
        content.put("solutionOrigin", changed ? editor : prd.content.getOrDefault("solutionOrigin", "unknown"));
        prd.content = content;
        prd.currentVersion = prd.currentVersion + 1;
        prd.status = status == null ? PrdStatus.DRAFT : status;
        saveVersion(prd, changeSummary == null || changeSummary.isBlank() ? "Edited by a person" : changeSummary.trim());
        audit.record(workspaceId, CurrentUser.get().id(), "PRD_SAVED", "PRD", prd.id, Map.of("version", prd.currentVersion));
        return view(prd);
    }

    @Transactional
    public List<TicketView> generateTickets(UUID workspaceId, UUID prdId) {
        access.requireMember(workspaceId);
        ProductRequirement prd = require(workspaceId, prdId);
        if (prd.status != PrdStatus.APPROVED) {
            throw ApiException.badRequest("prd_not_approved", "Approve the PRD before drafting engineering tickets.");
        }
        List<Map<String, Object>> stories = stories(prd.content);
        if (stories.isEmpty()) {
            stories = List.of(Map.of("story", prd.title, "acceptanceCriteria", List.of("Meets the PRD requirements.")));
        }
        List<TicketView> created = new ArrayList<>();
        int index = 1;
        for (Map<String, Object> story : stories) {
            GeneratedTicket ticket = new GeneratedTicket();
            ticket.workspaceId = workspaceId;
            ticket.prdId = prd.id;
            ticket.prdVersion = prd.currentVersion;
            ticket.title = clip(String.valueOf(story.getOrDefault("story", prd.title)), 200);
            ticket.description = "PRD: " + prd.title + "\n\n" + story.getOrDefault("story", "")
                    + "\n\nCustomer quotes stay in the PRD and are marked verified there. This ticket text is a draft.";
            ticket.requirements = requirementsText(prd.content);
            ticket.acceptanceCriteria = join(story.get("acceptanceCriteria"));
            ticket.dependencies = join(prd.content.get("dependencies"));
            ticket.testCases = "Verify each acceptance criterion with the customer scenario in the PRD.\nConfirm verified quotes were not rewritten.\nCheck the empty and error paths called out in open questions.";
            ticket.status = TicketDraftStatus.DRAFT;
            tickets.save(ticket);
            created.add(ticketView(ticket));
            index++;
        }
        audit.record(workspaceId, CurrentUser.get().id(), "TICKETS_DRAFTED", "PRD", prd.id, Map.of("count", created.size()));
        return created;
    }

    @Transactional
    public TicketView updateTicket(UUID workspaceId, UUID ticketId, TicketWrite write) {
        access.requireMember(workspaceId);
        GeneratedTicket ticket = requireTicket(workspaceId, ticketId);
        if (ticket.status == TicketDraftStatus.PUBLISHED) {
            throw ApiException.conflict("This ticket was already published.");
        }
        if (write.title() != null && !write.title().isBlank()) ticket.title = clip(write.title(), 200);
        if (write.description() != null) ticket.description = write.description();
        if (write.requirements() != null) ticket.requirements = write.requirements();
        if (write.acceptanceCriteria() != null) ticket.acceptanceCriteria = write.acceptanceCriteria();
        if (write.dependencies() != null) ticket.dependencies = write.dependencies();
        if (write.testCases() != null) ticket.testCases = write.testCases();
        return ticketView(ticket);
    }

    @Transactional
    public TicketView publish(UUID workspaceId, UUID ticketId, boolean confirm) {
        access.requireMember(workspaceId);
        if (!confirm) {
            throw ApiException.badRequest("approval_required", "Explicit approval is required before creating an external issue.");
        }
        GeneratedTicket ticket = requireTicket(workspaceId, ticketId);
        if (ticket.status == TicketDraftStatus.PUBLISHED) {
            throw ApiException.conflict("This ticket was already published.");
        }
        ProductRequirement prd = prds.findLockedByIdAndWorkspaceId(ticket.prdId, workspaceId)
                .orElseThrow(() -> ApiException.notFound("PRD not found."));
        if (prd.status != PrdStatus.APPROVED) {
            throw ApiException.badRequest("prd_not_approved", "Approve the PRD before creating an issue.");
        }
        if (ticket.prdVersion == null || ticket.prdVersion != prd.currentVersion) {
            throw ApiException.conflict("This ticket is from an older or unknown PRD version. Draft a new ticket.");
        }
        ticket.status = TicketDraftStatus.APPROVED;
        ticket.approvedBy = CurrentUser.get().id();
        if (jira.selected(workspaceId)) {
            JiraPublisher.Published published = jira.publish(workspaceId, ticket, CurrentUser.get().fullName());
            ticket.issueTracker = "JIRA";
            ticket.externalIssueKey = published.key();
            ticket.externalIssueUrl = published.url();
            ticket.demoIssue = published.demo();
            ticket.status = TicketDraftStatus.PUBLISHED;
            audit.record(workspaceId, CurrentUser.get().id(), "JIRA_ISSUE_APPROVED", "GENERATED_TICKET", ticket.id,
                    Map.of("key", published.key(), "url", published.url(), "demo", published.demo()));
            return ticketView(ticket);
        }
        GithubPublisher.Published published = github.publish(workspaceId, ticket);
        ticket.githubIssueNumber = published.number();
        ticket.githubIssueUrl = published.url();
        ticket.issueTracker = "GITHUB";
        ticket.externalIssueKey = "#" + published.number();
        ticket.externalIssueUrl = published.url();
        ticket.demoIssue = published.demo();
        ticket.status = TicketDraftStatus.PUBLISHED;
        audit.record(workspaceId, CurrentUser.get().id(), "GITHUB_ISSUE_APPROVED", "GENERATED_TICKET", ticket.id,
                Map.of("url", published.url(), "demo", published.demo()));
        return ticketView(ticket);
    }

    @Transactional(readOnly = true)
    public List<TicketView> tickets(UUID workspaceId, UUID prdId) {
        access.requireMember(workspaceId);
        require(workspaceId, prdId);
        return tickets.findByPrdIdOrderByCreatedAtAsc(prdId).stream().map(this::ticketView).toList();
    }

    private List<PrdComposer.Evidence> evidence(UUID workspaceId, UUID opportunityId) {
        List<PrdComposer.Evidence> evidence = new ArrayList<>();
        for (var link : links.findById_OpportunityId(opportunityId)) {
            Feedback item = feedback.findByIdAndWorkspaceId(link.id.feedbackId, workspaceId).orElse(null);
            if (item == null) continue;
            String name = item.customerId == null ? "Unknown customer"
                    : customers.findById(item.customerId).map(customer -> customer.name).orElse("Unknown customer");
            evidence.add(new PrdComposer.Evidence(item.id.toString(), name, UntrustedText.quote(item.body, 240)));
        }
        return evidence;
    }

    @SuppressWarnings("unchecked")
    private void preserveEvidence(ProductRequirement prd, Map<String, Object> incoming) {
        Object previous = prd.content.get("evidence");
        if (previous instanceof List<?> verified) {
            incoming.put("evidence", verified);
        }
    }

    private void saveVersion(ProductRequirement prd, String summary) {
        PrdVersion version = new PrdVersion();
        version.prdId = prd.id;
        version.versionNumber = prd.currentVersion;
        version.content = new LinkedHashMap<>(prd.content);
        version.changeSummary = clip(summary, 400);
        version.createdBy = CurrentUser.get().id();
        versions.save(version);
    }

    private PrdView view(ProductRequirement prd) {
        List<VersionView> history = versions.findByPrdIdOrderByVersionNumberDesc(prd.id).stream()
                .map(version -> new VersionView(version.id, version.versionNumber, version.changeSummary, version.createdAt.toString()))
                .toList();
        return new PrdView(prd.id, prd.opportunityId, prd.title, prd.status.name(), prd.currentVersion, prd.content, history);
    }

    private ProductRequirement require(UUID workspaceId, UUID prdId) {
        return prds.findByIdAndWorkspaceId(prdId, workspaceId).orElseThrow(() -> ApiException.notFound("PRD not found."));
    }

    private GeneratedTicket requireTicket(UUID workspaceId, UUID ticketId) {
        return tickets.findLockedByIdAndWorkspaceId(ticketId, workspaceId).orElseThrow(() -> ApiException.notFound("Draft ticket not found."));
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> stories(Map<String, Object> content) {
        Object value = content.get("userStories");
        if (!(value instanceof List<?> list)) return List.of();
        List<Map<String, Object>> stories = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                stories.add((Map<String, Object>) map);
            }
        }
        return stories;
    }

    @SuppressWarnings("unchecked")
    private String requirementsText(Map<String, Object> content) {
        Object value = content.get("functionalRequirements");
        if (!(value instanceof List<?> list)) return "";
        List<String> lines = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                Object origin = map.get("origin");
                lines.add(map.get("id") + ": " + map.get("text") + " (origin: " + (origin == null ? "suggestion" : origin) + ")");
            }
        }
        return String.join("\n", lines);
    }

    private String join(Object value) {
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).reduce((a, b) -> a + "\n" + b).orElse("");
        }
        return value == null ? "" : String.valueOf(value);
    }

    private TicketView ticketView(GeneratedTicket ticket) {
        return new TicketView(ticket.id, ticket.prdId, ticket.prdVersion, ticket.title, ticket.description, ticket.requirements,
                ticket.acceptanceCriteria, ticket.dependencies, ticket.testCases, ticket.status.name(),
                ticket.githubIssueNumber, ticket.githubIssueUrl, ticket.demoIssue, ticket.issueTracker,
                ticket.externalIssueKey, ticket.externalIssueUrl);
    }

    private static String clip(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }

    public record PrdView(UUID id, UUID opportunityId, String title, String status, int currentVersion,
                          Map<String, Object> content, List<VersionView> versions) {}
    public record VersionView(UUID id, int versionNumber, String changeSummary, String createdAt) {}
    public record TicketView(UUID id, UUID prdId, Integer prdVersion, String title, String description, String requirements, String acceptanceCriteria,
                             String dependencies, String testCases, String status, Integer githubIssueNumber, String githubIssueUrl,
                             boolean demoIssue, String issueTracker, String externalIssueKey, String externalIssueUrl) {}
    public record TicketWrite(String title, String description, String requirements, String acceptanceCriteria, String dependencies, String testCases) {}
    public record PublishRequest(boolean confirm) {}
    public record SaveRequest(Map<String, Object> content, String changeSummary, PrdStatus status) {}
}
