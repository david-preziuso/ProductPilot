package com.productpilot.mcp;

import com.productpilot.audit.AuditService;
import com.productpilot.common.ApiException;
import com.productpilot.persistence.WorkspaceMemberRepository;
import com.productpilot.security.UserPrincipal;
import com.productpilot.workspace.WorkspaceAccess;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Creates, lists, revokes and verifies MCP access tokens.
 *
 * <p>A token belongs to one user in one workspace and is read-only. The raw value is returned once at
 * creation; only its SHA-256 hash is stored, so a database leak does not leak usable tokens.
 */
@Service
public class McpTokenService {
    public static final String TOKEN_PREFIX = "ppmcp_";
    static final int MAX_ACTIVE_TOKENS = 10;
    private static final Duration LAST_USED_RESOLUTION = Duration.ofMinutes(1);

    private final McpAccessTokenRepository tokens;
    private final WorkspaceMemberRepository members;
    private final WorkspaceAccess access;
    private final AuditService audit;
    private final SecureRandom random = new SecureRandom();

    public McpTokenService(McpAccessTokenRepository tokens, WorkspaceMemberRepository members,
                           WorkspaceAccess access, AuditService audit) {
        this.tokens = tokens;
        this.members = members;
        this.access = access;
        this.audit = audit;
    }

    @Transactional
    public CreatedToken create(UUID workspaceId, String name, String scope) {
        access.requireMember(workspaceId);
        UserPrincipal user = access.current();
        String label = name == null ? "" : name.trim();
        if (label.isEmpty() || label.length() > 80) {
            throw ApiException.badRequest("invalid_name", "Give the token a name between 1 and 80 characters.");
        }
        long active = tokens.findByWorkspaceIdAndUserIdOrderByCreatedAtDesc(workspaceId, user.id()).stream()
                .filter(McpAccessToken::active)
                .count();
        if (active >= MAX_ACTIVE_TOKENS) {
            throw ApiException.badRequest("too_many_tokens", "Revoke an existing token before creating another.");
        }

        McpScope tokenScope;
        try {
            tokenScope = scope == null || scope.isBlank() ? McpScope.READ : McpScope.valueOf(scope.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("invalid_scope", "Scope must be READ or DRAFT.");
        }

        byte[] secret = new byte[32];
        random.nextBytes(secret);
        String raw = TOKEN_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(secret);

        McpAccessToken token = new McpAccessToken();
        token.workspaceId = workspaceId;
        token.userId = user.id();
        token.name = label;
        token.tokenHash = hash(raw);
        token.tokenPrefix = raw.substring(0, 12);
        token.scope = tokenScope.name();
        tokens.save(token);

        audit.record(workspaceId, user.id(), "mcp.token_created", "mcp_token", token.id,
                Map.of("name", label, "scope", tokenScope.name()));
        return new CreatedToken(view(token), raw);
    }

    @Transactional(readOnly = true)
    public List<TokenView> list(UUID workspaceId) {
        access.requireMember(workspaceId);
        return tokens.findByWorkspaceIdAndUserIdOrderByCreatedAtDesc(workspaceId, access.current().id()).stream()
                .map(McpTokenService::view)
                .toList();
    }

    @Transactional
    public TokenView revoke(UUID workspaceId, UUID tokenId) {
        access.requireMember(workspaceId);
        UUID userId = access.current().id();
        McpAccessToken token = tokens.findByIdAndWorkspaceIdAndUserId(tokenId, workspaceId, userId)
                .orElseThrow(() -> ApiException.notFound("Token not found."));
        if (token.revokedAt == null) {
            token.revokedAt = Instant.now();
            audit.record(workspaceId, userId, "mcp.token_revoked", "mcp_token", token.id, Map.of("name", token.name));
        }
        return view(token);
    }

    /**
     * Resolves a raw bearer token. Returns empty when the token is unknown, revoked, or the user is no longer a
     * member of the workspace (so removing someone from a workspace also cuts off their AI assistant).
     */
    @Transactional
    public Optional<McpAuth> authenticate(String raw) {
        if (raw == null || !raw.startsWith(TOKEN_PREFIX) || raw.length() > 200) {
            return Optional.empty();
        }
        return tokens.findByTokenHash(hash(raw))
                .filter(McpAccessToken::active)
                .filter(token -> members.findByWorkspaceIdAndUserId(token.workspaceId, token.userId).isPresent())
                .map(token -> {
                    Instant now = Instant.now();
                    if (token.lastUsedAt == null || token.lastUsedAt.isBefore(now.minus(LAST_USED_RESOLUTION))) {
                        token.lastUsedAt = now;
                    }
                    return new McpAuth(token.id, token.userId, token.workspaceId, scopeOf(token));
                });
    }

    static String hash(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static McpScope scopeOf(McpAccessToken token) {
        return McpScope.DRAFT.name().equals(token.scope) ? McpScope.DRAFT : McpScope.READ;
    }

    private static TokenView view(McpAccessToken token) {
        return new TokenView(token.id, token.name, token.tokenPrefix + "…", scopeOf(token).name(), token.createdAt.toString(),
                token.lastUsedAt == null ? null : token.lastUsedAt.toString(),
                token.revokedAt == null ? null : token.revokedAt.toString(), token.active());
    }

    public record CreateRequest(String name, String scope) {}
    public record TokenView(UUID id, String name, String preview, String scope, String createdAt, String lastUsedAt,
                            String revokedAt, boolean active) {}
    /** The only response that ever contains the raw token. */
    public record CreatedToken(TokenView token, String secret) {}
}
