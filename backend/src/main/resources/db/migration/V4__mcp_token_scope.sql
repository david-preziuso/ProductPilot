-- MCP tokens are read-only unless the owner grants DRAFT, which lets an assistant create drafts
-- (proposed opportunities and PRD drafts) that a person still has to review and approve in the app.
ALTER TABLE mcp_access_tokens
    ADD COLUMN scope VARCHAR(16) NOT NULL DEFAULT 'READ';
