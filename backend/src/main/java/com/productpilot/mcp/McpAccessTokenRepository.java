package com.productpilot.mcp;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface McpAccessTokenRepository extends JpaRepository<McpAccessToken, UUID> {
    Optional<McpAccessToken> findByTokenHash(String tokenHash);
    List<McpAccessToken> findByWorkspaceIdAndUserIdOrderByCreatedAtDesc(UUID workspaceId, UUID userId);
    Optional<McpAccessToken> findByIdAndWorkspaceIdAndUserId(UUID id, UUID workspaceId, UUID userId);
}
