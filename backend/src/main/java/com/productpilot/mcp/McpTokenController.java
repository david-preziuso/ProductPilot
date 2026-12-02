package com.productpilot.mcp;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Settings API for the signed-in user's MCP tokens. Requires the normal app login (JWT), never an MCP token. */
@RestController
public class McpTokenController {
    private final McpTokenService tokens;

    public McpTokenController(McpTokenService tokens) {
        this.tokens = tokens;
    }

    @GetMapping("/api/workspaces/{workspaceId}/mcp-tokens")
    public List<McpTokenService.TokenView> list(@PathVariable UUID workspaceId) {
        return tokens.list(workspaceId);
    }

    @PostMapping("/api/workspaces/{workspaceId}/mcp-tokens")
    @ResponseStatus(HttpStatus.CREATED)
    public McpTokenService.CreatedToken create(@PathVariable UUID workspaceId,
                                               @RequestBody McpTokenService.CreateRequest request) {
        return tokens.create(workspaceId, request.name(), request.scope());
    }

    @DeleteMapping("/api/workspaces/{workspaceId}/mcp-tokens/{tokenId}")
    public McpTokenService.TokenView revoke(@PathVariable UUID workspaceId, @PathVariable UUID tokenId) {
        return tokens.revoke(workspaceId, tokenId);
    }
}
