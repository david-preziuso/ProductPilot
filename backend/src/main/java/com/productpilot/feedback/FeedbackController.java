package com.productpilot.feedback;

import com.productpilot.clustering.ClusteringService;
import com.productpilot.domain.Domain.FeedbackCategory;
import com.productpilot.domain.Domain.FeedbackSource;
import com.productpilot.domain.Domain.FeedbackStatus;
import com.productpilot.domain.Domain.PriorityLevel;
import com.productpilot.common.PageResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
public class FeedbackController {
    private final FeedbackService feedback;
    private final ClusteringService clustering;

    public FeedbackController(FeedbackService feedback, ClusteringService clustering) {
        this.feedback = feedback;
        this.clustering = clustering;
    }

    @PostMapping("/api/public/feedback")
    @ResponseStatus(HttpStatus.CREATED)
    public FeedbackService.PublicResult ingest(@Valid @RequestBody PublicRequest request, HttpServletRequest http) {
        String ip = http.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank()) {
            ip = http.getRemoteAddr();
        }
        return feedback.ingest(new FeedbackService.PublicSubmission(request.projectId(), request.name(), request.email(),
                request.title(), request.description(), request.productArea(), request.kind(), request.companyWebsite()),
                http.getHeader("Origin"), ip);
    }

    @GetMapping("/api/public/projects/{publicId}/areas")
    public List<String> areas(@PathVariable String publicId, HttpServletRequest http) {
        String ip = http.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank()) {
            ip = http.getRemoteAddr();
        }
        return feedback.publicAreas(publicId, ip);
    }

    @GetMapping("/api/workspaces/{workspaceId}/feedback")
    public PageResponse<FeedbackService.ListItem> list(@PathVariable UUID workspaceId,
                                                       @RequestParam(required = false) String q,
                                                       @RequestParam(required = false) FeedbackStatus status,
                                                       @RequestParam(required = false) FeedbackCategory category,
                                                       @RequestParam(required = false) PriorityLevel priority,
                                                       @RequestParam(required = false) String productArea,
                                                       @RequestParam(required = false) FeedbackSource source,
                                                       @RequestParam(defaultValue = "0") int page,
                                                       @RequestParam(defaultValue = "25") int size,
                                                       @RequestParam(required = false) String sort) {
        return feedback.list(workspaceId, q, status, category, priority, productArea, source, page, size, sort);
    }

    @PostMapping("/api/workspaces/{workspaceId}/feedback")
    @ResponseStatus(HttpStatus.CREATED)
    public FeedbackService.Detail create(@PathVariable UUID workspaceId, @Valid @RequestBody ManualBody request) {
        return feedback.createManual(workspaceId, new FeedbackService.ManualRequest(request.customerName(), request.customerEmail(),
                request.organization(), request.title(), request.body(), request.productArea(), request.source(), request.submitterType()));
    }

    @GetMapping("/api/workspaces/{workspaceId}/product-areas")
    public List<String> areas(@PathVariable UUID workspaceId) {
        return feedback.productAreas(workspaceId);
    }

    @GetMapping("/api/workspaces/{workspaceId}/feedback/{feedbackId}")
    public FeedbackService.Detail detail(@PathVariable UUID workspaceId, @PathVariable UUID feedbackId) {
        return feedback.detail(workspaceId, feedbackId);
    }

    @PatchMapping("/api/workspaces/{workspaceId}/feedback/{feedbackId}")
    public FeedbackService.Detail update(@PathVariable UUID workspaceId, @PathVariable UUID feedbackId,
                                         @RequestBody FeedbackService.UpdateRequest request) {
        return feedback.update(workspaceId, feedbackId, request);
    }

    @PostMapping("/api/workspaces/{workspaceId}/feedback/{feedbackId}/notes")
    public FeedbackService.Detail note(@PathVariable UUID workspaceId, @PathVariable UUID feedbackId, @RequestBody Map<String, String> body) {
        return feedback.addNote(workspaceId, feedbackId, body.get("body"));
    }

    @PostMapping("/api/workspaces/{workspaceId}/feedback/{feedbackId}/reanalyze")
    public FeedbackService.Detail reanalyze(@PathVariable UUID workspaceId, @PathVariable UUID feedbackId,
                                            @RequestParam(defaultValue = "false") boolean force) {
        return feedback.reanalyze(workspaceId, feedbackId, force);
    }

    @GetMapping("/api/workspaces/{workspaceId}/themes")
    public List<ClusteringService.ThemeView> themes(@PathVariable UUID workspaceId) {
        return clustering.list(workspaceId);
    }

    @PostMapping("/api/workspaces/{workspaceId}/themes/refresh")
    public List<ClusteringService.ThemeView> refresh(@PathVariable UUID workspaceId) {
        return clustering.refresh(workspaceId);
    }

    @PostMapping("/api/workspaces/{workspaceId}/themes")
    public ClusteringService.ThemeView createTheme(@PathVariable UUID workspaceId, @RequestBody ClusteringService.ThemeRequest request) {
        return clustering.createManual(workspaceId, request.title(), request.feedbackIds());
    }

    @PostMapping("/api/workspaces/{workspaceId}/themes/{themeId}/confirm")
    public ClusteringService.ThemeView confirm(@PathVariable UUID workspaceId, @PathVariable UUID themeId) {
        return clustering.confirm(workspaceId, themeId);
    }

    @PostMapping("/api/workspaces/{workspaceId}/themes/merge")
    public ClusteringService.ThemeView merge(@PathVariable UUID workspaceId, @RequestBody ClusteringService.MergeRequest request) {
        return clustering.merge(workspaceId, request.sourceId(), request.targetId());
    }

    @org.springframework.web.bind.annotation.DeleteMapping("/api/workspaces/{workspaceId}/themes/{themeId}/feedback/{feedbackId}")
    public void unlink(@PathVariable UUID workspaceId, @PathVariable UUID themeId, @PathVariable UUID feedbackId) {
        clustering.unlink(workspaceId, themeId, feedbackId);
    }

    public record PublicRequest(
            @NotBlank String projectId,
            @NotBlank @Size(max = 160) String name,
            @NotBlank @Email String email,
            @Size(max = 200) String title,
            @NotBlank @Size(min = 10, max = 5000) String description,
            @Size(max = 120) String productArea,
            com.productpilot.domain.Domain.SubmitterType kind,
            String companyWebsite
    ) {}

    public record ManualBody(
            @NotBlank @Size(max = 160) String customerName,
            @NotBlank @Email String customerEmail,
            @Size(max = 160) String organization,
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(min = 10, max = 5000) String body,
            @Size(max = 120) String productArea,
            com.productpilot.domain.Domain.FeedbackSource source,
            com.productpilot.domain.Domain.SubmitterType submitterType
    ) {}
}
