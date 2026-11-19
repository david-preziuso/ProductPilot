package com.productpilot.workspace;

import com.productpilot.audit.AuditService;
import com.productpilot.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
public class WorkspaceController {
    private final WorkspaceService workspaces;
    private final AuditService audit;

    public WorkspaceController(WorkspaceService workspaces, AuditService audit) {
        this.workspaces = workspaces;
        this.audit = audit;
    }

    @GetMapping("/api/workspaces/{workspaceId}")
    public WorkspaceService.WorkspaceView get(@PathVariable UUID workspaceId) {
        return workspaces.get(workspaceId);
    }

    @PatchMapping("/api/workspaces/{workspaceId}")
    public WorkspaceService.WorkspaceView rename(@PathVariable UUID workspaceId, @Valid @RequestBody WorkspaceService.RenameRequest request) {
        return workspaces.rename(workspaceId, request.name());
    }

    @GetMapping("/api/workspaces/{workspaceId}/members")
    public List<WorkspaceService.MemberView> members(@PathVariable UUID workspaceId) {
        return workspaces.members(workspaceId);
    }

    @PostMapping("/api/workspaces/{workspaceId}/members")
    public WorkspaceService.MemberView addMember(@PathVariable UUID workspaceId, @Valid @RequestBody WorkspaceService.MemberRequest request) {
        WorkspaceService.MemberView member = workspaces.addMember(workspaceId, request.email(), request.role());
        audit.record(workspaceId, CurrentUser.get().id(), "MEMBER_ADDED", "WORKSPACE_MEMBER", member.userId(), Map.of("email", member.email()));
        return member;
    }

    @GetMapping("/api/workspaces/{workspaceId}/project")
    public WorkspaceService.ProjectView project(@PathVariable UUID workspaceId) {
        return workspaces.project(workspaceId);
    }

    @PatchMapping("/api/workspaces/{workspaceId}/project")
    public WorkspaceService.ProjectView updateProject(@PathVariable UUID workspaceId, @Valid @RequestBody WorkspaceService.ProjectUpdate request) {
        return workspaces.updateProject(workspaceId, request.name(), request.allowedDomains(), request.accentColor());
    }

    @GetMapping("/api/workspaces/{workspaceId}/priority-weights")
    public WorkspaceService.WeightView weights(@PathVariable UUID workspaceId) {
        return workspaces.weights(workspaceId);
    }
}
