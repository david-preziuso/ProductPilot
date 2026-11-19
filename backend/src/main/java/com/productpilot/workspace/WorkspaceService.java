package com.productpilot.workspace;

import com.productpilot.auth.AuthService;
import com.productpilot.common.ApiException;
import com.productpilot.domain.Domain.IntegrationProvider;
import com.productpilot.domain.Domain.MemberRole;
import com.productpilot.persistence.Entities.PriorityWeight;
import com.productpilot.persistence.Entities.Project;
import com.productpilot.persistence.Entities.UserAccount;
import com.productpilot.persistence.Entities.Workspace;
import com.productpilot.persistence.Entities.WorkspaceMember;
import com.productpilot.persistence.IntegrationConnectionRepository;
import com.productpilot.persistence.PriorityWeightRepository;
import com.productpilot.persistence.ProjectRepository;
import com.productpilot.persistence.UserRepository;
import com.productpilot.persistence.WorkspaceMemberRepository;
import com.productpilot.persistence.WorkspaceRepository;
import com.productpilot.prioritization.PriorityScorer;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class WorkspaceService {
    private final WorkspaceAccess access;
    private final WorkspaceRepository workspaces;
    private final WorkspaceMemberRepository members;
    private final UserRepository users;
    private final ProjectRepository projects;
    private final PriorityWeightRepository weights;
    private final IntegrationConnectionRepository connections;

    public WorkspaceService(WorkspaceAccess access, WorkspaceRepository workspaces, WorkspaceMemberRepository members,
                            UserRepository users, ProjectRepository projects, PriorityWeightRepository weights,
                            IntegrationConnectionRepository connections) {
        this.access = access;
        this.workspaces = workspaces;
        this.members = members;
        this.users = users;
        this.projects = projects;
        this.weights = weights;
        this.connections = connections;
    }

    @Transactional(readOnly = true)
    public WorkspaceView get(UUID workspaceId) {
        WorkspaceMember member = access.requireMember(workspaceId);
        Workspace workspace = workspaces.findById(workspaceId).orElseThrow(() -> ApiException.notFound("Workspace not found."));
        return new WorkspaceView(workspace.id, workspace.name, workspace.slug, workspace.demo, member.role);
    }

    @Transactional
    public WorkspaceView rename(UUID workspaceId, String name) {
        access.requireOwner(workspaceId);
        Workspace workspace = workspaces.findById(workspaceId).orElseThrow(() -> ApiException.notFound("Workspace not found."));
        workspace.name = name.trim();
        return get(workspaceId);
    }

    @Transactional(readOnly = true)
    public List<MemberView> members(UUID workspaceId) {
        access.requireMember(workspaceId);
        return members.findByWorkspaceId(workspaceId).stream().map(member -> {
            UserAccount user = users.findById(member.userId).orElse(null);
            return new MemberView(member.userId, user == null ? "Unknown" : user.fullName, user == null ? "" : user.email, member.role);
        }).toList();
    }

    @Transactional
    public MemberView addMember(UUID workspaceId, String email, MemberRole role) {
        access.requireOwner(workspaceId);
        UserAccount user = users.findByEmailIgnoreCase(AuthService.normalizeEmail(email))
                .orElseThrow(() -> ApiException.notFound("That person needs a ProductPilot account before they can be added."));
        if (members.findByWorkspaceIdAndUserId(workspaceId, user.id).isPresent()) {
            throw ApiException.conflict("That person is already in this workspace.");
        }
        WorkspaceMember member = new WorkspaceMember();
        member.workspaceId = workspaceId;
        member.userId = user.id;
        member.role = role == null ? MemberRole.MEMBER : role;
        members.save(member);
        return new MemberView(user.id, user.fullName, user.email, member.role);
    }

    @Transactional(readOnly = true)
    public ProjectView project(UUID workspaceId) {
        access.requireMember(workspaceId);
        return projectView(requireProject(workspaceId));
    }

    @Transactional
    public ProjectView updateProject(UUID workspaceId, String name, String allowedDomains, String accentColor) {
        access.requireOwner(workspaceId);
        Project project = requireProject(workspaceId);
        if (name != null && !name.isBlank()) {
            project.name = name.trim();
        }
        if (allowedDomains != null) {
            project.allowedDomains = allowedDomains.trim();
        }
        if (accentColor != null && !accentColor.isBlank()) {
            project.accentColor = accentColor.trim();
        }
        return projectView(project);
    }

    @Transactional(readOnly = true)
    public WeightView weights(UUID workspaceId) {
        access.requireMember(workspaceId);
        return weightView(requireWeights(workspaceId));
    }

    @Transactional
    public WeightView updateWeights(UUID workspaceId, WeightUpdate update) {
        access.requireOwner(workspaceId);
        PriorityWeight weight = requireWeights(workspaceId);
        PriorityScorer.Weights parsed = new PriorityScorer.Weights(update.customers(), update.frequency(), update.urgency(),
                update.alignment(), update.impact(), update.effort());
        try {
            parsed.validate();
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("validation_error", ex.getMessage());
        }
        weight.customersWeight = parsed.customers();
        weight.frequencyWeight = parsed.frequency();
        weight.urgencyWeight = parsed.urgency();
        weight.alignmentWeight = parsed.alignment();
        weight.impactWeight = parsed.impact();
        weight.effortWeight = parsed.effort();
        weight.updatedAt = Instant.now();
        return weightView(weight);
    }

    public PriorityScorer.Weights scorerWeights(UUID workspaceId) {
        PriorityWeight weight = requireWeights(workspaceId);
        return new PriorityScorer.Weights(weight.customersWeight, weight.frequencyWeight, weight.urgencyWeight,
                weight.alignmentWeight, weight.impactWeight, weight.effortWeight);
    }

    public Project requireProject(UUID workspaceId) {
        return projects.findFirstByWorkspaceId(workspaceId).orElseThrow(() -> ApiException.notFound("Project not found."));
    }

    private PriorityWeight requireWeights(UUID workspaceId) {
        return weights.findById(workspaceId).orElseGet(() -> {
            PriorityWeight created = new PriorityWeight();
            created.workspaceId = workspaceId;
            return weights.save(created);
        });
    }

    private ProjectView projectView(Project project) {
        boolean githubDemo = connections.findByWorkspaceIdAndProvider(project.workspaceId, IntegrationProvider.GITHUB)
                .map(connection -> connection.demoMode).orElse(true);
        return new ProjectView(project.id, project.name, project.publicId, project.allowedDomains, project.accentColor, githubDemo);
    }

    private WeightView weightView(PriorityWeight weight) {
        return new WeightView(weight.customersWeight, weight.frequencyWeight, weight.urgencyWeight,
                weight.alignmentWeight, weight.impactWeight, weight.effortWeight);
    }

    public record WorkspaceView(UUID id, String name, String slug, boolean demo, MemberRole role) {}
    public record MemberView(UUID userId, String fullName, String email, MemberRole role) {}
    public record ProjectView(UUID id, String name, String publicId, String allowedDomains, String accentColor, boolean githubDemo) {}
    public record WeightView(int customers, int frequency, int urgency, int alignment, int impact, int effort) {}
    public record WeightUpdate(
            @Min(0) @Max(100) int customers,
            @Min(0) @Max(100) int frequency,
            @Min(0) @Max(100) int urgency,
            @Min(0) @Max(100) int alignment,
            @Min(0) @Max(100) int impact,
            @Min(0) @Max(100) int effort
    ) {}
    public record ProjectUpdate(@Size(max = 160) String name, @Size(max = 500) String allowedDomains, @Size(max = 20) String accentColor) {}
    public record RenameRequest(@NotBlank @Size(max = 160) String name) {}
    public record MemberRequest(@NotBlank String email, MemberRole role) {}
}
