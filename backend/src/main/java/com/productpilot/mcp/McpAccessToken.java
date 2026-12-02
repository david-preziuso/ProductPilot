package com.productpilot.mcp;

import com.productpilot.persistence.Entities.Identified;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * A read-only token that lets an MCP client (an AI assistant) read one workspace on behalf of one user.
 * Only the SHA-256 hash is stored; the raw token is shown to the user once.
 */
@Entity
@Table(name = "mcp_access_tokens")
public class McpAccessToken extends Identified {
    @Column(name = "workspace_id", nullable = false)
    public UUID workspaceId;
    @Column(name = "user_id", nullable = false)
    public UUID userId;
    @Column(nullable = false, length = 80)
    public String name;
    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    public String tokenHash;
    @Column(name = "token_prefix", nullable = false, length = 16)
    public String tokenPrefix;
    @Column(name = "last_used_at")
    public Instant lastUsedAt;
    @Column(name = "revoked_at")
    public Instant revokedAt;
    /** READ (default) or DRAFT. See {@link McpScope}. */
    @Column(nullable = false, length = 16)
    public String scope = McpScope.READ.name();

    public boolean active() {
        return revokedAt == null;
    }
}
