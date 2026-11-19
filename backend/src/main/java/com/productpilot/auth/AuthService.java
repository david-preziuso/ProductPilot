package com.productpilot.auth;

import com.productpilot.common.ApiException;
import com.productpilot.domain.Domain.IntegrationProvider;
import com.productpilot.domain.Domain.MemberRole;
import com.productpilot.persistence.Entities.IntegrationConnection;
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
import com.productpilot.security.JwtService;
import com.productpilot.system.SystemStatusService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class AuthService {
    private final UserRepository users;
    private final WorkspaceRepository workspaces;
    private final WorkspaceMemberRepository members;
    private final ProjectRepository projects;
    private final PriorityWeightRepository weights;
    private final IntegrationConnectionRepository connections;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final SystemStatusService systemStatus;

    public AuthService(UserRepository users, WorkspaceRepository workspaces, WorkspaceMemberRepository members,
                       ProjectRepository projects, PriorityWeightRepository weights,
                       IntegrationConnectionRepository connections, PasswordEncoder passwordEncoder,
                       JwtService jwtService, SystemStatusService systemStatus) {
        this.users = users;
        this.workspaces = workspaces;
        this.members = members;
        this.projects = projects;
        this.weights = weights;
        this.connections = connections;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.systemStatus = systemStatus;
    }

    @Transactional
    public Session register(String email, String password, String fullName, boolean demo) {
        String normalized = normalizeEmail(email);
        validatePassword(password);
        if (users.existsByEmailIgnoreCase(normalized)) {
            throw ApiException.conflict("An account with that email already exists.");
        }
        UserAccount user = new UserAccount();
        user.email = normalized;
        user.fullName = fullName.trim();
        user.passwordHash = passwordEncoder.encode(password);
        users.save(user);

        Workspace workspace = new Workspace();
        workspace.name = demo ? "Northstar Analytics" : fullName.trim() + "'s workspace";
        workspace.slug = uniqueSlug(demo ? "northstar" : slug(workspace.name));
        workspace.demo = demo;
        workspaces.save(workspace);

        WorkspaceMember member = new WorkspaceMember();
        member.workspaceId = workspace.id;
        member.userId = user.id;
        member.role = MemberRole.OWNER;
        members.save(member);

        Project project = new Project();
        project.workspaceId = workspace.id;
        project.name = demo ? "Northstar App" : "Main project";
        project.publicId = demo ? "pp_demo_northstar" : "pp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        project.allowedDomains = "localhost,127.0.0.1";
        project.accentColor = "#1f6f54";
        projects.save(project);

        PriorityWeight weight = new PriorityWeight();
        weight.workspaceId = workspace.id;
        weights.save(weight);

        saveConnection(workspace.id, IntegrationProvider.EMAIL, "SIMULATOR", true, Map.of("mode", "simulator"));
        saveConnection(workspace.id, IntegrationProvider.GITHUB, "DEMO", true, Map.of("mode", "demo"));
        return session(user);
    }

    @Transactional(readOnly = true)
    public Session login(String email, String password) {
        UserAccount user = users.findByEmailIgnoreCase(normalizeEmail(email))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "invalid_credentials", "Email or password is incorrect."));
        if (!passwordEncoder.matches(password, user.passwordHash)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "invalid_credentials", "Email or password is incorrect.");
        }
        return session(user);
    }

    @Transactional(readOnly = true)
    public Session sessionFor(UUID userId) {
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "Sign in required."));
        return session(user);
    }

    private Session session(UserAccount user) {
        List<WorkspaceCard> cards = new ArrayList<>();
        for (WorkspaceMember member : members.findByUserId(user.id)) {
            workspaces.findById(member.workspaceId).ifPresent(workspace ->
                    cards.add(new WorkspaceCard(workspace.id, workspace.name, workspace.slug, member.role, workspace.demo)));
        }
        String token = jwtService.createToken(user.id, user.email, user.fullName);
        return new Session(token, new UserCard(user.id, user.email, user.fullName), cards, systemStatus.status());
    }

    private void saveConnection(UUID workspaceId, IntegrationProvider provider, String status, boolean demo, Map<String, Object> config) {
        IntegrationConnection connection = new IntegrationConnection();
        connection.workspaceId = workspaceId;
        connection.provider = provider;
        connection.status = status;
        connection.demoMode = demo;
        connection.config = new LinkedHashMap<>(config);
        connections.save(connection);
    }

    private String uniqueSlug(String base) {
        String slug = base;
        int suffix = 2;
        while (workspaces.existsBySlug(slug)) {
            slug = base + "-" + suffix++;
        }
        return slug;
    }

    static String slug(String name) {
        String value = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (value.isBlank()) {
            value = "workspace";
        }
        return value.substring(0, Math.min(value.length(), 60));
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    static void validatePassword(String password) {
        if (password == null || password.length() < 8 || password.length() > 72
                || !password.chars().anyMatch(Character::isLetter)
                || !password.chars().anyMatch(Character::isDigit)) {
            throw ApiException.badRequest("validation_error", "Use 8 to 72 characters with at least one letter and one number.");
        }
    }

    public record UserCard(UUID id, String email, String fullName) {}
    public record WorkspaceCard(UUID id, String name, String slug, MemberRole role, boolean demo) {}
    public record Session(String token, UserCard user, List<WorkspaceCard> workspaces, SystemStatusService.View system) {}
}
