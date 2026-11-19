package com.productpilot.feedback;

import com.productpilot.ai.AnalysisService;
import com.productpilot.audit.AuditService;
import com.productpilot.clustering.ClusteringService;
import com.productpilot.clustering.EmbeddingService;
import com.productpilot.common.ApiException;
import com.productpilot.common.PageResponse;
import com.productpilot.common.Pages;
import com.productpilot.common.RateLimiter;
import com.productpilot.config.AppProperties;
import com.productpilot.customer.CustomerService;
import com.productpilot.domain.Domain.FeedbackCategory;
import com.productpilot.domain.Domain.FeedbackSource;
import com.productpilot.domain.Domain.FeedbackStatus;
import com.productpilot.domain.Domain.PriorityLevel;
import com.productpilot.domain.Domain.SubmitterType;
import com.productpilot.persistence.AiAnalysisRepository;
import com.productpilot.persistence.AuditEventRepository;
import com.productpilot.persistence.CustomerRepository;
import com.productpilot.persistence.Entities.AiAnalysis;
import com.productpilot.persistence.Entities.AuditEvent;
import com.productpilot.persistence.Entities.Customer;
import com.productpilot.persistence.Entities.Feedback;
import com.productpilot.persistence.Entities.Project;
import com.productpilot.persistence.Entities.UserAccount;
import com.productpilot.persistence.FeedbackRepository;
import com.productpilot.persistence.ProjectRepository;
import com.productpilot.persistence.SupportTicketRepository;
import com.productpilot.persistence.UserRepository;
import com.productpilot.security.CurrentUser;
import com.productpilot.support.TicketService;
import com.productpilot.workspace.WorkspaceAccess;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class FeedbackService {
    private final WorkspaceAccess access;
    private final FeedbackRepository feedback;
    private final AiAnalysisRepository analyses;
    private final CustomerService customers;
    private final CustomerRepository customerRepository;
    private final UserRepository users;
    private final ProjectRepository projects;
    private final SupportTicketRepository tickets;
    private final TicketService ticketService;
    private final AuditEventRepository events;
    private final AuditService audit;
    private final AnalysisService analysisService;
    private final EmbeddingService embeddings;
    private final ClusteringService clustering;
    private final RateLimiter rateLimiter;
    private final AppProperties properties;
    private final EntityManager entityManager;

    public FeedbackService(WorkspaceAccess access, FeedbackRepository feedback, AiAnalysisRepository analyses,
                           CustomerService customers, CustomerRepository customerRepository, UserRepository users,
                           ProjectRepository projects, SupportTicketRepository tickets, TicketService ticketService,
                           AuditEventRepository events, AuditService audit, AnalysisService analysisService,
                           EmbeddingService embeddings, ClusteringService clustering, RateLimiter rateLimiter,
                           AppProperties properties, EntityManager entityManager) {
        this.access = access;
        this.feedback = feedback;
        this.analyses = analyses;
        this.customers = customers;
        this.customerRepository = customerRepository;
        this.users = users;
        this.projects = projects;
        this.tickets = tickets;
        this.ticketService = ticketService;
        this.events = events;
        this.audit = audit;
        this.analysisService = analysisService;
        this.embeddings = embeddings;
        this.clustering = clustering;
        this.rateLimiter = rateLimiter;
        this.properties = properties;
        this.entityManager = entityManager;
    }

    @Transactional
    public PublicResult ingest(PublicSubmission submission, String origin, String ip) {
        String title = submission.title();
        if (title == null || title.isBlank()) {
            title = defaultTitle(submission);
        }
        SubmissionGuard.check(submission.companyWebsite(), title, submission.description());
        rateLimiter.check("widget:" + ip + ":" + submission.projectId(), properties.getPublicRateLimitPerMinute());
        Project project = projects.findByPublicId(submission.projectId())
                .orElseThrow(() -> ApiException.notFound("Unknown project."));
        SubmissionGuard.checkOrigin(project.allowedDomains, origin);
        var existing = recentDuplicate(project.workspaceId, submission.email(), submission.description());
        if (existing != null) {
            return new PublicResult(existing.id, "Thanks, we already have this note.", true);
        }
        Feedback created = create(new NewFeedback(project.workspaceId, project.id, submission.name(), submission.email(),
                null, title, submission.description(), submission.productArea(), FeedbackSource.WIDGET,
                submission.kind() == null ? SubmitterType.GENERAL : submission.kind(), true, null));
        return new PublicResult(created.id, "Thanks. Your note is in the team's inbox.", false);
    }

    @Transactional
    public Detail createManual(UUID workspaceId, ManualRequest request) {
        access.requireMember(workspaceId);
        SubmissionGuard.check(null, request.title(), request.body());
        Project project = projects.findFirstByWorkspaceId(workspaceId).orElse(null);
        Feedback created = create(new NewFeedback(workspaceId, project == null ? null : project.id, request.customerName(),
                request.customerEmail(), request.organization(), request.title(), request.body(), request.productArea(),
                request.source() == null ? FeedbackSource.MANUAL : request.source(), request.submitterType(), true,
                CurrentUser.get().id()));
        return detail(workspaceId, created.id);
    }

    @Transactional
    public Feedback create(NewFeedback command) {
        Customer customer = customers.findOrCreate(command.workspaceId(), command.customerEmail(), command.customerName(), command.organization());
        Feedback item = new Feedback();
        item.workspaceId = command.workspaceId();
        item.projectId = command.projectId();
        item.customerId = customer.id;
        item.source = command.source();
        item.submitterType = command.submitterType();
        item.title = command.title().trim();
        item.body = command.body().trim();
        item.productArea = canonicalizeArea(command.workspaceId(), command.productArea());
        item.status = FeedbackStatus.NEW;
        if (command.createdAt() != null) {
            item.createdAt = command.createdAt();
            item.updatedAt = command.createdAt();
        }
        feedback.save(item);
        applyAnalysis(item, false);
        entityManager.flush();
        embeddings.upsert(item.workspaceId, item.id, item.title + "\n" + item.body);
        if (command.suggest()) {
            clustering.suggest(item);
        }
        audit.record(item.workspaceId, command.actorId(), "FEEDBACK_CREATED", "FEEDBACK", item.id,
                Map.of("source", item.source.name()));
        if (item.source == FeedbackSource.WIDGET && item.submitterType == SubmitterType.SUPPORT_QUESTION) {
            ticketService.open(item.workspaceId, item.id, customer.id, item.title, item.body, item.priority,
                    customer.email, customer.name, command.actorId());
        }
        return item;
    }

    @Transactional(readOnly = true)
    public PageResponse<ListItem> list(UUID workspaceId, String q, FeedbackStatus status, FeedbackCategory category,
                                       PriorityLevel priority, String productArea, FeedbackSource source, int page, int size, String sort) {
        access.requireMember(workspaceId);
        Specification<Feedback> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("workspaceId"), workspaceId));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (category != null) predicates.add(cb.equal(root.get("category"), category));
            if (priority != null) predicates.add(cb.equal(root.get("priority"), priority));
            if (source != null) predicates.add(cb.equal(root.get("source"), source));
            if (productArea != null && !productArea.isBlank()) predicates.add(cb.equal(root.get("productArea"), productArea));
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(cb.like(cb.lower(root.get("title")), like), cb.like(cb.lower(root.get("body")), like)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<Feedback> result = feedback.findAll(spec, Pages.of(page, size, sort));
        return PageResponse.of(result.map(this::listItem));
    }

    @Transactional(readOnly = true)
    public Detail detail(UUID workspaceId, UUID feedbackId) {
        access.requireMember(workspaceId);
        return toDetail(require(workspaceId, feedbackId));
    }

    @Transactional
    public Detail update(UUID workspaceId, UUID feedbackId, UpdateRequest request) {
        access.requireMember(workspaceId);
        Feedback item = require(workspaceId, feedbackId);
        Map<String, Object> changes = new LinkedHashMap<>();
        if (request.status() != null && request.status() != item.status) {
            changes.put("status", request.status().name());
            item.status = request.status();
        }
        if (request.priority() != null) {
            item.priority = request.priority();
            changes.put("priority", request.priority().name());
        }
        if (request.category() != null && request.category() != item.category) {
            item.category = request.category();
            item.categoryLocked = true;
            analyses.findByFeedbackId(item.id).ifPresent(analysis -> analysis.userCorrected = true);
            changes.put("category", request.category().name());
        }
        if (request.productArea() != null) {
            item.productArea = canonicalizeArea(workspaceId, request.productArea());
        }
        if (request.assignedTo() != null) {
            users.findById(request.assignedTo()).orElseThrow(() -> ApiException.notFound("Assignee not found."));
            item.assignedTo = request.assignedTo();
        }
        if (request.title() != null && !request.title().isBlank()) {
            item.title = request.title().trim();
        }
        if (!changes.isEmpty()) {
            audit.record(workspaceId, CurrentUser.get().id(), "FEEDBACK_UPDATED", "FEEDBACK", item.id, changes);
        }
        return toDetail(item);
    }

    @Transactional
    public Detail reanalyze(UUID workspaceId, UUID feedbackId, boolean force) {
        access.requireMember(workspaceId);
        Feedback item = require(workspaceId, feedbackId);
        if (item.categoryLocked && !force) {
            throw ApiException.conflict("This classification was corrected by a person. Pass force=true to replace it.");
        }
        if (force) {
            item.categoryLocked = false;
        }
        applyAnalysis(item, true);
        entityManager.flush();
        embeddings.upsert(item.workspaceId, item.id, item.title + "\n" + item.body);
        clustering.suggest(item);
        audit.record(workspaceId, CurrentUser.get().id(), "FEEDBACK_REANALYZED", "FEEDBACK", item.id, Map.of("force", force));
        return toDetail(item);
    }

    @Transactional
    public Detail addNote(UUID workspaceId, UUID feedbackId, String body) {
        access.requireMember(workspaceId);
        Feedback item = require(workspaceId, feedbackId);
        if (body == null || body.isBlank()) {
            throw ApiException.badRequest("validation_error", "Write a note before saving.");
        }
        audit.record(workspaceId, CurrentUser.get().id(), "NOTE", "FEEDBACK", item.id, Map.of("body", body.trim()));
        return toDetail(item);
    }

    @Transactional(readOnly = true)
    public List<String> publicAreas(String publicId, String ip) {
        rateLimiter.check("areas:" + ip + ":" + publicId, properties.getPublicRateLimitPerMinute());
        Project project = projects.findByPublicId(publicId).orElseThrow(() -> ApiException.notFound("Unknown project."));
        return distinctAreas(project.workspaceId);
    }

    @Transactional(readOnly = true)
    public List<String> productAreas(UUID workspaceId) {
        access.requireMember(workspaceId);
        return distinctAreas(workspaceId);
    }

    private List<String> distinctAreas(UUID workspaceId) {
        return feedback.findByWorkspaceId(workspaceId).stream()
                .map(item -> item.productArea)
                .filter(area -> area != null && !area.isBlank())
                .distinct()
                .sorted()
                .toList();
    }

    private String canonicalizeArea(UUID workspaceId, String area) {
        String value = blankToNull(area);
        if (value == null) {
            return null;
        }
        return distinctAreas(workspaceId).stream()
                .filter(existing -> existing.equalsIgnoreCase(value))
                .findFirst()
                .orElse(value);
    }

    public Feedback require(UUID workspaceId, UUID feedbackId) {
        return feedback.findByIdAndWorkspaceId(feedbackId, workspaceId)
                .orElseThrow(() -> ApiException.notFound("Feedback not found."));
    }

    private void applyAnalysis(Feedback item, boolean replace) {
        AnalysisService.Result result = analysisService.analyze(item.title, item.body, item.productArea);
        AiAnalysis analysis = analyses.findByFeedbackId(item.id).orElseGet(AiAnalysis::new);
        analysis.feedbackId = item.id;
        analysis.workspaceId = item.workspaceId;
        analysis.provider = result.provider();
        analysis.model = result.model();
        analysis.category = result.analysis().category();
        analysis.summary = result.analysis().summary();
        analysis.problem = result.analysis().problem();
        analysis.productArea = result.analysis().productArea();
        analysis.urgency = result.analysis().urgency();
        analysis.sentiment = result.analysis().sentiment();
        analysis.labels = new ArrayList<>(result.analysis().labels());
        analysis.supportingText = result.analysis().supportingText();
        analysis.confidence = BigDecimal.valueOf(result.analysis().confidence());
        analysis.rawJson = new LinkedHashMap<>(result.raw());
        analysis.userCorrected = false;
        if (analysis.duplicateCandidates == null) {
            analysis.duplicateCandidates = new ArrayList<>();
        }
        analyses.save(analysis);
        if (!item.categoryLocked) {
            item.category = analysis.category;
            if (item.productArea == null) {
                item.productArea = analysis.productArea;
            }
            if (item.priority == null || replace) {
                item.priority = analysis.urgency;
            }
        }
    }

    private Feedback recentDuplicate(UUID workspaceId, String email, String body) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return customerRepository.findByWorkspaceIdAndEmailIgnoreCase(workspaceId, email.trim().toLowerCase(Locale.ROOT))
                .flatMap(customer -> feedback.findByWorkspaceIdAndCustomerId(workspaceId, customer.id).stream()
                        .filter(item -> item.body.equals(body.trim()) && item.createdAt.isAfter(Instant.now().minus(15, ChronoUnit.MINUTES)))
                        .findFirst())
                .orElse(null);
    }

    private ListItem listItem(Feedback item) {
        Customer customer = item.customerId == null ? null : customerRepository.findById(item.customerId).orElse(null);
        return new ListItem(item.id, item.title, item.status.name(), item.priority == null ? null : item.priority.name(),
                item.category == null ? null : item.category.name(), item.productArea, item.source.name(),
                customer == null ? null : customer.name, customer == null ? null : customer.email,
                assigneeName(item.assignedTo), item.createdAt.toString());
    }

    private Detail toDetail(Feedback item) {
        Customer customer = item.customerId == null ? null : customerRepository.findById(item.customerId).orElse(null);
        AiAnalysis analysis = analyses.findByFeedbackId(item.id).orElse(null);
        List<ActivityView> activity = events.findByWorkspaceIdAndEntityTypeAndEntityIdOrderByCreatedAtAsc(item.workspaceId, "FEEDBACK", item.id)
                .stream().map(this::activity).toList();
        List<TicketRef> ticketRefs = tickets.findByFeedbackId(item.id).stream()
                .map(ticket -> new TicketRef(ticket.id, ticket.subject, ticket.status.name(), ticket.priority.name()))
                .toList();
        return new Detail(item.id, item.title, item.body, item.status.name(), item.priority == null ? null : item.priority.name(),
                item.category == null ? null : item.category.name(), item.categoryLocked, item.productArea, item.source.name(),
                item.submitterType == null ? null : item.submitterType.name(),
                customer == null ? null : customer.id, customer == null ? null : customer.name, customer == null ? null : customer.email,
                customers.organizationName(customer == null ? null : customer.organizationId),
                item.assignedTo, assigneeName(item.assignedTo), item.createdAt.toString(), item.updatedAt.toString(),
                analysis == null ? null : analysisView(analysis), clustering.similar(item), activity, ticketRefs);
    }

    private ActivityView activity(AuditEvent event) {
        String actor = event.actorId == null ? "System" : users.findById(event.actorId).map(user -> user.fullName).orElse("Teammate");
        String note = event.metadata == null ? null : String.valueOf(event.metadata.getOrDefault("body", ""));
        return new ActivityView(event.id, event.action, actor, event.createdAt.toString(), "NOTE".equals(event.action) ? note : null, event.metadata);
    }

    private AnalysisView analysisView(AiAnalysis analysis) {
        return new AnalysisView(analysis.provider.name(), analysis.model, analysis.category.name(), analysis.summary,
                analysis.problem, analysis.productArea, analysis.urgency == null ? null : analysis.urgency.name(),
                analysis.sentiment == null ? null : analysis.sentiment.name(), analysis.labels, analysis.supportingText,
                analysis.confidence, analysis.userCorrected);
    }

    private String assigneeName(UUID userId) {
        if (userId == null) return null;
        return users.findById(userId).map(user -> user.fullName).orElse(null);
    }

    private static String defaultTitle(PublicSubmission submission) {
        if (submission.title() != null && !submission.title().isBlank()) {
            return submission.title().trim();
        }
        String body = submission.description().trim();
        return body.length() <= 80 ? body : body.substring(0, 80).trim();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String fullName(UserAccount user) {
        return user.fullName;
    }

    public record NewFeedback(UUID workspaceId, UUID projectId, String customerName, String customerEmail, String organization,
                              String title, String body, String productArea, FeedbackSource source, SubmitterType submitterType,
                              boolean suggest, UUID actorId, Instant createdAt) {
        public NewFeedback(UUID workspaceId, UUID projectId, String customerName, String customerEmail, String organization,
                           String title, String body, String productArea, FeedbackSource source, SubmitterType submitterType,
                           boolean suggest, UUID actorId) {
            this(workspaceId, projectId, customerName, customerEmail, organization, title, body, productArea, source, submitterType, suggest, actorId, null);
        }
    }

    public record PublicSubmission(String projectId, String name, String email, String title, String description,
                                   String productArea, SubmitterType kind, String companyWebsite) {}
    public record PublicResult(UUID id, String message, boolean duplicate) {}
    public record ManualRequest(String customerName, String customerEmail, String organization, String title, String body,
                                String productArea, FeedbackSource source, SubmitterType submitterType) {}
    public record UpdateRequest(FeedbackStatus status, PriorityLevel priority, FeedbackCategory category, String productArea,
                                UUID assignedTo, String title) {}
    public record ListItem(UUID id, String title, String status, String priority, String category, String productArea,
                           String source, String customerName, String customerEmail, String assignee, String createdAt) {}
    public record AnalysisView(String provider, String model, String category, String summary, String problem, String productArea,
                               String urgency, String sentiment, List<String> labels, String supportingText, BigDecimal confidence,
                               boolean userCorrected) {}
    public record ActivityView(UUID id, String action, String actor, String createdAt, String note, Map<String, Object> metadata) {}
    public record TicketRef(UUID id, String subject, String status, String priority) {}
    public record Detail(UUID id, String title, String body, String status, String priority, String category, boolean categoryLocked,
                         String productArea, String source, String submitterType, UUID customerId, String customerName,
                         String customerEmail, String organization, UUID assignedTo, String assignee, String createdAt,
                         String updatedAt, AnalysisView analysis, List<ClusteringService.SimilarView> similar,
                         List<ActivityView> activity, List<TicketRef> tickets) {}
}
