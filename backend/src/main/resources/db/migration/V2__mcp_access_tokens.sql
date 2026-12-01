-- Read-only access tokens that let an AI assistant (via MCP) read one workspace.
-- Only a SHA-256 hash of each token is stored; the token itself is shown once at creation.
CREATE TABLE mcp_access_tokens (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL REFERENCES workspaces (id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name VARCHAR(80) NOT NULL,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    token_prefix VARCHAR(16) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    last_used_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ
);

CREATE INDEX idx_mcp_tokens_workspace_user ON mcp_access_tokens (workspace_id, user_id, created_at DESC);
