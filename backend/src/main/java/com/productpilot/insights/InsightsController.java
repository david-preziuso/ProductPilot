package com.productpilot.insights;

import com.productpilot.domain.Domain.FeedbackCategory;
import com.productpilot.domain.Domain.PriorityLevel;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
public class InsightsController {
    private final InsightsService insights;

    public InsightsController(InsightsService insights) {
        this.insights = insights;
    }

    @GetMapping("/api/workspaces/{workspaceId}/insights")
    public InsightsService.InsightsView insights(@PathVariable UUID workspaceId,
                                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                                 @RequestParam(required = false) String productArea,
                                                 @RequestParam(required = false) UUID customerId,
                                                 @RequestParam(required = false) FeedbackCategory category,
                                                 @RequestParam(required = false) PriorityLevel priority) {
        return insights.build(workspaceId, from, to, productArea, customerId, category, priority);
    }
}
