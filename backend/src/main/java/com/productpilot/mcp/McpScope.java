package com.productpilot.mcp;

/**
 * What an MCP access token may do.
 *
 * <ul>
 *   <li>{@link #READ}: the read-only tools only.</li>
 *   <li>{@link #DRAFT}: also the draft tools, which create proposals a person must review and approve in the app.
 *       No scope can approve, publish, or delete anything.</li>
 * </ul>
 */
public enum McpScope {
    READ,
    DRAFT
}
