package com.productpilot.roadmap;

import com.productpilot.common.ApiException;
import com.productpilot.customer.CustomerCounter;
import com.productpilot.domain.Domain.RoadmapStatus;
import com.productpilot.persistence.Entities.ProductOpportunity;
import com.productpilot.persistence.Entities.RoadmapHistory;
import com.productpilot.persistence.Entities.RoadmapItem;
import com.productpilot.persistence.FeedbackRepository;
import com.productpilot.persistence.OpportunityFeedbackLinkRepository;
import com.productpilot.persistence.ProductOpportunityRepository;
import com.productpilot.persistence.RoadmapHistoryRepository;
import com.productpilot.persistence.RoadmapItemRepository;
import com.productpilot.security.CurrentUser;
import com.productpilot.workspace.WorkspaceAccess;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class RoadmapService {
    private final WorkspaceAccess access;
    private final RoadmapItemRepository items;
    private final RoadmapHistoryRepository history;
    private final ProductOpportunityRepository opportunities;
    private final OpportunityFeedbackLinkRepository links;
    private final FeedbackRepository feedback;

    public RoadmapService(WorkspaceAccess access, RoadmapItemRepository items, RoadmapHistoryRepository history,
                          ProductOpportunityRepository opportunities, OpportunityFeedbackLinkRepository links,
                          FeedbackRepository feedback) {
        this.access = access;
        this.items = items;
        this.history = history;
        this.opportunities = opportunities;
        this.links = links;
        this.feedback = feedback;
    }

    @Transactional(readOnly = true)
    public List<Card> board(UUID workspaceId) {
        access.requireMember(workspaceId);
        return items.findByWorkspaceIdOrderByPositionAsc(workspaceId).stream().map(this::card).toList();
    }

    @Transactional
    public List<Card> move(UUID workspaceId, UUID itemId, RoadmapStatus status, int position) {
        access.requireMember(workspaceId);
        RoadmapItem item = items.findByIdAndWorkspaceId(itemId, workspaceId)
                .orElseThrow(() -> ApiException.notFound("Roadmap item not found."));
        RoadmapStatus previous = item.status;
        int previousPosition = item.position;
        List<RoadmapItem> destination = new ArrayList<>(items.findByWorkspaceIdAndStatusOrderByPositionAsc(workspaceId, status));
        destination.removeIf(existing -> existing.id.equals(item.id));
        int index = Math.max(0, Math.min(position, destination.size()));
        item.status = status;
        destination.add(index, item);
        for (int i = 0; i < destination.size(); i++) {
            destination.get(i).position = i;
            destination.get(i).status = status;
        }
        if (previous != status) {
            int cursor = 0;
            for (RoadmapItem other : items.findByWorkspaceIdAndStatusOrderByPositionAsc(workspaceId, previous)) {
                if (!other.id.equals(item.id)) {
                    other.position = cursor++;
                }
            }
        }
        opportunities.findById(item.opportunityId).ifPresent(opportunity -> opportunity.status = status);
        RoadmapHistory entry = new RoadmapHistory();
        entry.roadmapItemId = item.id;
        entry.workspaceId = workspaceId;
        entry.fromStatus = previous;
        entry.toStatus = status;
        entry.fromPosition = previousPosition;
        entry.toPosition = item.position;
        entry.actorId = CurrentUser.get().id();
        entry.note = previous == status ? "Reordered" : "Moved by a person";
        history.save(entry);
        return board(workspaceId);
    }

    @Transactional(readOnly = true)
    public List<HistoryView> history(UUID workspaceId, UUID itemId) {
        access.requireMember(workspaceId);
        items.findByIdAndWorkspaceId(itemId, workspaceId).orElseThrow(() -> ApiException.notFound("Roadmap item not found."));
        return history.findByRoadmapItemIdOrderByCreatedAtAsc(itemId).stream()
                .map(entry -> new HistoryView(entry.id, entry.fromStatus == null ? null : entry.fromStatus.name(),
                        entry.toStatus.name(), entry.fromPosition, entry.toPosition, entry.note, entry.createdAt.toString()))
                .toList();
    }

    private Card card(RoadmapItem item) {
        ProductOpportunity opportunity = opportunities.findById(item.opportunityId).orElse(null);
        int customers = 0;
        int feedbackCount = 0;
        if (opportunity != null) {
            List<UUID> customerIds = new ArrayList<>();
            for (var link : links.findById_OpportunityId(opportunity.id)) {
                feedbackCount++;
                feedback.findById(link.id.feedbackId).ifPresent(row -> customerIds.add(row.customerId));
            }
            customers = CustomerCounter.distinct(customerIds);
        }
        return new Card(item.id, item.opportunityId, opportunity == null ? "Opportunity" : opportunity.title,
                opportunity == null ? "" : opportunity.problemStatement, item.status.name(), item.position,
                opportunity == null ? null : opportunity.priorityScore, opportunity == null ? null : opportunity.ownerId,
                customers, feedbackCount);
    }

    public record MoveRequest(RoadmapStatus status, int position) {}
    public record Card(UUID id, UUID opportunityId, String title, String problemStatement, String status, int position,
                       java.math.BigDecimal priorityScore, UUID ownerId, int distinctCustomers, int feedbackCount) {}
    public record HistoryView(UUID id, String fromStatus, String toStatus, Integer fromPosition, Integer toPosition, String note, String createdAt) {}
}
