package com.productpilot.mcp;

import java.util.UUID;

/**
 * The verified identity behind an MCP request: which token, which user, and the single workspace it may read.
 * Set by {@link McpAuthFilter} and handed to every tool call through the MCP transport context, so tools never
 * take the workspace from model-supplied arguments.
 */
public record McpAuth(UUID tokenId, UUID userId, UUID workspaceId, McpScope scope) {
    public static final String ATTRIBUTE = McpAuth.class.getName();

    public boolean canDraft() {
        return scope == McpScope.DRAFT;
    }
}
