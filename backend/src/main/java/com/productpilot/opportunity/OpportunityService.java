package com.productpilot.opportunity;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.productpilot.audit.AuditService;
import com.productpilot.common.ApiException;
import com.productpilot.customer.CustomerCounter;
import com.productpilot.domain.Domain.RoadmapStatus;
import com.productpilot.persistence.Entities.Feedback;
import com.productpilot.persistence.Entities.OpportunityFeedbackLink;
import com.productpilot.persistence.Entities.OpportunityLinkId;
import com.productpilot.persistence.Entities.ProductOpportunity;
import com.productpilot.persistence.Entities.RoadmapHistory;
import com.productpilot.persistence.Entities.RoadmapItem;
import com.productpilot.persistence.FeedbackRepository;
import com.productpilot.persistence.OpportunityFeedbackLinkRepository;
import com.productpilot.persistence.ProductOpportunityRepository;
import com.productpilot.persistence.RoadmapHistoryRepository;
import com.productpilot.persistence.RoadmapItemRepository;
import com.productpilot.prioritization.PriorityScorer;
import com.productpilot.security.CurrentUser;
import com.productpilot.workspace.WorkspaceAccess;
import com.productpilot.workspace.WorkspaceService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class OpportunityService {
    private final WorkspaceAccess access;
    private final WorkspaceService workspaces;
    private final ProductOpportunityRepository opportunities;
    private final OpportunityFeedbackLinkRepository links;
    private final FeedbackRepository feedback;
    private final RoadmapItemRepository roadmap;
    private final RoadmapHistoryRepository history;
    private final AuditService audit;
    private final ObjectMapper mapper;

    public OpportunityService(WorkspaceAccess access, WorkspaceService workspaces, ProductOpportunityRepository opportunities,
                              OpportunityFeedbackLinkRepository links, FeedbackRepository feedback, RoadmapItemRepository roadmap,
                              RoadmapHistoryRepository history, AuditService audit, ObjectMapper mapper) {
        this.access = access;
        this.workspaces = workspaces;
        this.opportunities = opportunities;
        this.links = links;
        this.feedback = feedback;
        this.roadmap = roadmap;
        this.history = history;
        this.audit = audit;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<Card> list(UUID workspaceId) {
        access.requireMember(workspaceId);
        return opportunities.findByWorkspaceIdOrderByPriorityScoreDesc(workspaceId).stream().map(this::card).toList();
    }

    @Transactional(readOnly = true)
    public Detail get(UUID workspaceId, UUID opportunityId) {
        access.requireMember(workspaceId);
        return detail(require(workspaceId, opportunityId));
    }

    @Transactional
    public Detail create(UUID workspaceId, WriteRequest request) {
        access.requireMember(workspaceId);
        ProductOpportunity opportunity = new ProductOpportunity();
        opportunity.workspaceId = workspaceId;
        apply(opportunity, request);
        opportunity.ownerId = request.ownerId() == null ? CurrentUser.get().id() : request.ownerId();
        opportunity.status = request.status() == null ? RoadmapStatus.UNDER_CONSIDERATION : request.status();
        opportunities.save(opportunity);
        if (request.feedbackIds() != null) {
            for (UUID feedbackId : request.feedbackIds()) {
                link(workspaceId, opportunity.id, feedbackId);
            }
        }
        RoadmapItem item = new RoadmapItem();
        item.workspaceId = workspaceId;
        item.opportunityId = opportunity.id;
        item.status = opportunity.status;
        item.position = roadmap.findByWorkspaceIdAndStatusOrderByPositionAsc(workspaceId, opportunity.status).size();
        item.ownerId = opportunity.ownerId;
        roadmap.save(item);
        history(item, null, item.status, null, item.position, "Opportunity created");
        rescore(opportunity);
        audit.record(workspaceId, CurrentUser.get().id(), "OPPORTUNITY_CREATED", "OPPORTUNITY", opportunity.id, Map.of("title", opportunity.title));
        return detail(opportunity);
    }

    @Transactional
    public Detail update(UUID workspaceId, UUID opportunityId, WriteRequest request) {
        access.requireMember(workspaceId);
        ProductOpportunity opportunity = require(workspaceId, opportunityId);
        RoadmapStatus previous = opportunity.status;
        apply(opportunity, request);
        if (request.ownerId() != null) {
            opportunity.ownerId = request.ownerId();
        }
        if (request.status() != null && request.status() != previous) {
            opportunity.status = request.status();
            roadmap.findByOpportunityId(opportunity.id).ifPresent(item -> {
                int position = roadmap.findByWorkspaceIdAndStatusOrderByPositionAsc(workspaceId, request.status()).size();
                history(item, item.status, request.status(), item.position, position, "Status updated from the opportunity");
                item.status = request.status();
                item.position = position;
            });
        }
        rescore(opportunity);
        audit.record(workspaceId, CurrentUser.get().id(), "OPPORTUNITY_UPDATED", "OPPORTUNITY", opportunity.id, Map.of("title", opportunity.title));
        return detail(opportunity);
    }

    @Transactional
    public Detail linkFeedback(UUID workspaceId, UUID opportunityId, UUID feedbackId) {
        access.requireMember(workspaceId);
        require(workspaceId, opportunityId);
        link(workspaceId, opportunityId, feedbackId);
        ProductOpportunity opportunity = require(workspaceId, opportunityId);
        rescore(opportunity);
        return detail(opportunity);
    }

    @Transactional
    public Detail unlinkFeedback(UUID workspaceId, UUID opportunityId, UUID feedbackId) {
        access.requireMember(workspaceId);
        links.deleteById(new OpportunityLinkId(opportunityId, feedbackId));
        ProductOpportunity opportunity = require(workspaceId, opportunityId);
        rescore(opportunity);
        return detail(opportunity);
    }

    @Transactional
    public Detail merge(UUID workspaceId, UUID sourceId, UUID targetId) {
        access.requireMember(workspaceId);
        if (sourceId.equals(targetId)) {
            throw ApiException.badRequest("validation_error", "Choose two different opportunities.");
        }
        ProductOpportunity source = require(workspaceId, sourceId);
        ProductOpportunity target = require(workspaceId, targetId);
        for (OpportunityFeedbackLink link : links.findById_OpportunityId(sourceId)) {
            link(workspaceId, targetId, link.id.feedbackId);
        }
        source.status = RoadmapStatus.DECLINED;
        source.description = (source.description == null ? "" : source.description + "\n\n") + "Merged into " + target.title + ".";
        roadmap.findByOpportunityId(source.id).ifPresent(item -> {
            history(item, item.status, RoadmapStatus.DECLINED, item.position, item.position, "Merged into " + target.title);
            item.status = RoadmapStatus.DECLINED;
        });
        rescore(target);
        audit.record(workspaceId, CurrentUser.get().id(), "OPPORTUNITY_MERGED", "OPPORTUNITY", target.id,
                Map.of("source", source.title, "target", target.title));
        return detail(target);
    }

    @Transactional
    public void rescoreAll(UUID workspaceId) {
        access.requireMember(workspaceId);
        opportunities.findByWorkspaceIdOrderByPriorityScoreDesc(workspaceId).forEach(this::rescore);
    }

    public void rescore(ProductOpportunity opportunity) {
        List<Feedback> linked = linkedFeedback(opportunity);
        PriorityScorer.Result result = PriorityScorer.score(new PriorityScorer.Inputs(
                CustomerCounter.distinct(linked.stream().map(item -> item.customerId).toList()),
                linked.size(),
                opportunity.urgency,
                opportunity.strategicAlignment,
                opportunity.businessImpact,
                opportunity.effort
        ), workspaces.scorerWeights(opportunity.workspaceId));
        opportunity.priorityScore = BigDecimal.valueOf(result.score());
        opportunity.scoreExplanation = mapper.convertValue(result, new TypeReference<LinkedHashMap<String, Object>>() {});
    }

    private void apply(ProductOpportunity opportunity, WriteRequest request) {
        if (request.title() == null || request.title().isBlank()) {
            throw ApiException.badRequest("validation_error", "A title is required.");
        }
        if (request.problemStatement() == null || request.problemStatement().isBlank()) {
            throw ApiException.badRequest("validation_error", "A problem statement is required.");
        }
        opportunity.title = request.title().trim();
        opportunity.problemStatement = request.problemStatement().trim();
        opportunity.description = request.description();
        opportunity.urgency = scale(request.urgency(), "Urgency");
        opportunity.strategicAlignment = scale(request.strategicAlignment(), "Strategic alignment");
        opportunity.businessImpact = scale(request.businessImpact(), "Business impact");
        opportunity.effort = scale(request.effort(), "Effort");
    }

    private void link(UUID workspaceId, UUID opportunityId, UUID feedbackId) {
        feedback.findByIdAndWorkspaceId(feedbackId, workspaceId).orElseThrow(() -> ApiException.notFound("Feedback not found."));
        OpportunityLinkId id = new OpportunityLinkId(opportunityId, feedbackId);
        if (links.existsById(id)) {
            return;
        }
        OpportunityFeedbackLink link = new OpportunityFeedbackLink();
        link.id = id;
        links.save(link);
    }

    private void history(RoadmapItem item, RoadmapStatus from, RoadmapStatus to, Integer fromPosition, Integer toPosition, String note) {
        RoadmapHistory entry = new RoadmapHistory();
        entry.roadmapItemId = item.id;
        entry.workspaceId = item.workspaceId;
        entry.fromStatus = from;
        entry.toStatus = to;
        entry.fromPosition = fromPosition;
        entry.toPosition = toPosition;
        entry.actorId = CurrentUser.get().id();
        entry.note = note;
        history.save(entry);
    }

    private Detail detail(ProductOpportunity opportunity) {
        List<FeedbackRef> refs = new ArrayList<>();
        for (Feedback item : linkedFeedback(opportunity)) {
            refs.add(new FeedbackRef(item.id, item.title, item.category == null ? null : item.category.name(), item.customerId, item.createdAt.toString()));
        }
        int distinct = CustomerCounter.distinct(refs.stream().map(FeedbackRef::customerId).toList());
        return new Detail(opportunity.id, opportunity.title, opportunity.problemStatement, opportunity.description,
                distinct, refs.size(), opportunity.urgency, opportunity.strategicAlignment, opportunity.businessImpact,
                opportunity.effort, opportunity.priorityScore, opportunity.scoreExplanation, opportunity.ownerId,
                opportunity.status.name(), refs);
    }

    private Card card(ProductOpportunity opportunity) {
        List<Feedback> linked = linkedFeedback(opportunity);
        return new Card(opportunity.id, opportunity.title, opportunity.problemStatement, opportunity.status.name(),
                opportunity.priorityScore, CustomerCounter.distinct(linked.stream().map(item -> item.customerId).toList()),
                linked.size(), opportunity.urgency, opportunity.effort);
    }

    private List<Feedback> linkedFeedback(ProductOpportunity opportunity) {
        List<Feedback> linked = new ArrayList<>();
        for (OpportunityFeedbackLink link : links.findById_OpportunityId(opportunity.id)) {
            feedback.findByIdAndWorkspaceId(link.id.feedbackId, opportunity.workspaceId).ifPresent(linked::add);
        }
        return linked;
    }

    private ProductOpportunity require(UUID workspaceId, UUID opportunityId) {
        return opportunities.findByIdAndWorkspaceId(opportunityId, workspaceId)
                .orElseThrow(() -> ApiException.notFound("Opportunity not found."));
    }

    private Integer scale(Integer value, String label) {
        if (value == null) return null;
        if (value < 1 || value > 5) {
            throw ApiException.badRequest("validation_error", label + " must be between 1 and 5, or left blank.");
        }
        return value;
    }

    public record WriteRequest(String title, String problemStatement, String description, Integer urgency,
                               Integer strategicAlignment, Integer businessImpact, Integer effort, UUID ownerId,
                               RoadmapStatus status, List<UUID> feedbackIds) {}
    public record Card(UUID id, String title, String problemStatement, String status, BigDecimal priorityScore,
                       int distinctCustomers, int feedbackCount, Integer urgency, Integer effort) {}
    public record FeedbackRef(UUID id, String title, String category, UUID customerId, String createdAt) {}
    public record Detail(UUID id, String title, String problemStatement, String description, int distinctCustomers,
                         int feedbackCount, Integer urgency, Integer strategicAlignment, Integer businessImpact,
                         Integer effort, BigDecimal priorityScore, Map<String, Object> scoreExplanation, UUID ownerId,
                         String status, List<FeedbackRef> feedback) {}
    public record LinkRequest(UUID feedbackId) {}
    public record MergeRequest(UUID sourceId, UUID targetId) {}
}
