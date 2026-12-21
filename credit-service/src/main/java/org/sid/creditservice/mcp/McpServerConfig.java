package org.sid.creditservice.mcp;

import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class McpServerConfig {
    // Les méthodes @Tool de CreditMcpTools deviennent des outils MCP
    @Bean
    public ToolCallbackProvider creditTools(CreditMcpTools creditMcpTools) {
        return MethodToolCallbackProvider.builder().toolObjects(creditMcpTools).build();
    }
}
