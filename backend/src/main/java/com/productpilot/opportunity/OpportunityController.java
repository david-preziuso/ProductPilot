package com.productpilot.opportunity;

import com.productpilot.workspace.WorkspaceService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
public class OpportunityController {
    private final OpportunityService opportunities;
    private final WorkspaceService workspaces;

    public OpportunityController(OpportunityService opportunities, WorkspaceService workspaces) {
        this.opportunities = opportunities;
        this.workspaces = workspaces;
    }

    @GetMapping("/api/workspaces/{workspaceId}/opportunities")
    public List<OpportunityService.Card> list(@PathVariable UUID workspaceId) {
        return opportunities.list(workspaceId);
    }

    @PostMapping("/api/workspaces/{workspaceId}/opportunities")
    public OpportunityService.Detail create(@PathVariable UUID workspaceId, @RequestBody OpportunityService.WriteRequest request) {
        return opportunities.create(workspaceId, request);
    }

    @GetMapping("/api/workspaces/{workspaceId}/opportunities/{opportunityId}")
    public OpportunityService.Detail get(@PathVariable UUID workspaceId, @PathVariable UUID opportunityId) {
        return opportunities.get(workspaceId, opportunityId);
    }

    @PatchMapping("/api/workspaces/{workspaceId}/opportunities/{opportunityId}")
    public OpportunityService.Detail update(@PathVariable UUID workspaceId, @PathVariable UUID opportunityId,
                                            @RequestBody OpportunityService.WriteRequest request) {
        return opportunities.update(workspaceId, opportunityId, request);
    }

    @PostMapping("/api/workspaces/{workspaceId}/opportunities/{opportunityId}/feedback")
    public OpportunityService.Detail link(@PathVariable UUID workspaceId, @PathVariable UUID opportunityId,
                                          @RequestBody OpportunityService.LinkRequest request) {
        return opportunities.linkFeedback(workspaceId, opportunityId, request.feedbackId());
    }

    @DeleteMapping("/api/workspaces/{workspaceId}/opportunities/{opportunityId}/feedback/{feedbackId}")
    public OpportunityService.Detail unlink(@PathVariable UUID workspaceId, @PathVariable UUID opportunityId, @PathVariable UUID feedbackId) {
        return opportunities.unlinkFeedback(workspaceId, opportunityId, feedbackId);
    }

    @PostMapping("/api/workspaces/{workspaceId}/opportunities/merge")
    public OpportunityService.Detail merge(@PathVariable UUID workspaceId, @RequestBody OpportunityService.MergeRequest request) {
        return opportunities.merge(workspaceId, request.sourceId(), request.targetId());
    }

    @PostMapping("/api/workspaces/{workspaceId}/opportunities/rescore")
    public List<OpportunityService.Card> rescore(@PathVariable UUID workspaceId) {
        opportunities.rescoreAll(workspaceId);
        return opportunities.list(workspaceId);
    }

    @PutMapping("/api/workspaces/{workspaceId}/priority-weights")
    public WorkspaceService.WeightView updateWeights(@PathVariable UUID workspaceId, @Valid @RequestBody WorkspaceService.WeightUpdate request) {
        WorkspaceService.WeightView view = workspaces.updateWeights(workspaceId, request);
        opportunities.rescoreAll(workspaceId);
        return view;
    }
}
