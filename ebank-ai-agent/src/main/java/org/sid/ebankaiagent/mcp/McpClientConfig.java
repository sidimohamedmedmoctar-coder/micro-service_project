package org.sid.ebankaiagent.mcp;

import io.modelcontextprotocol.client.transport.customizer.McpSyncHttpClientRequestCustomizer;
import org.sid.ebankaiagent.security.ChatbotTokenService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Chaque requête vers un serveur MCP porte le jeton Keycloak du chatbot
@Configuration
public class McpClientConfig {
    @Bean
    public McpSyncHttpClientRequestCustomizer mcpBearerToken(ChatbotTokenService tokenService) {
        return (request, method, uri, body, context) ->
                request.setHeader("Authorization", "Bearer " + tokenService.getToken());
    }
}
