package com.productpilot.roadmap;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
public class RoadmapController {
    private final RoadmapService roadmap;

    public RoadmapController(RoadmapService roadmap) {
        this.roadmap = roadmap;
    }

    @GetMapping("/api/workspaces/{workspaceId}/roadmap")
    public List<RoadmapService.Card> board(@PathVariable UUID workspaceId) {
        return roadmap.board(workspaceId);
    }

    @PatchMapping("/api/workspaces/{workspaceId}/roadmap/{itemId}")
    public List<RoadmapService.Card> move(@PathVariable UUID workspaceId, @PathVariable UUID itemId,
                                         @RequestBody RoadmapService.MoveRequest request) {
        return roadmap.move(workspaceId, itemId, request.status(), request.position());
    }

    @GetMapping("/api/workspaces/{workspaceId}/roadmap/{itemId}/history")
    public List<RoadmapService.HistoryView> history(@PathVariable UUID workspaceId, @PathVariable UUID itemId) {
        return roadmap.history(workspaceId, itemId);
    }
}
