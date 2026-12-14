package org.sid.ebankservice.mcp;

import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class McpServerConfig {

    // Les méthodes @Tool d'EbankMcpTools deviennent des outils MCP
    @Bean
    public ToolCallbackProvider ebankTools(EbankMcpTools ebankMcpTools) {
        return MethodToolCallbackProvider.builder().toolObjects(ebankMcpTools).build();
    }
}
