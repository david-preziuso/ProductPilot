package com.productpilot.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.jackson.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpServerFeatures.SyncPromptSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.transport.WebMvcStreamableServerTransportProvider;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerStreamableHttpProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;

/**
 * Wires ProductPilot's tools and prompts into the Spring AI MCP server.
 *
 * <p>The transport provider replaces Spring AI's default only to add a context extractor: it copies the
 * {@link McpAuth} that {@link McpAuthFilter} verified for this HTTP request into the MCP transport context, which
 * the SDK hands to every tool call for that request. Tools read the workspace from there, never from arguments.
 */
@Configuration
public class McpServerConfig {

    @Bean
    public WebMvcStreamableServerTransportProvider webMvcStreamableServerTransportProvider(
            @Qualifier("mcpServerObjectMapper") ObjectMapper objectMapper,
            McpServerStreamableHttpProperties properties) {
        return WebMvcStreamableServerTransportProvider.builder()
                .jsonMapper(new JacksonMcpJsonMapper(objectMapper))
                .mcpEndpoint(properties.getMcpEndpoint())
                .keepAliveInterval(properties.getKeepAliveInterval())
                .disallowDelete(properties.isDisallowDelete())
                .contextExtractor(request -> request.attribute(McpAuth.ATTRIBUTE)
                        .map(auth -> McpTransportContext.create(Map.of(McpAuth.ATTRIBUTE, auth)))
                        .orElse(McpTransportContext.EMPTY))
                .build();
    }

    @Bean
    public List<SyncToolSpecification> productPilotMcpTools(McpTools tools) {
        return tools.specifications();
    }

    @Bean
    public List<SyncPromptSpecification> productPilotMcpPrompts(McpPrompts prompts) {
        return prompts.specifications();
    }
}
