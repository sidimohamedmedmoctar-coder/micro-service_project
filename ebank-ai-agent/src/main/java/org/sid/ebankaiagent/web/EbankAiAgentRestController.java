package org.sid.ebankaiagent.web;

import org.sid.ebankaiagent.agents.EbankAiAgent;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestController
public class EbankAiAgentRestController {
    private final EbankAiAgent agent;
    private final ToolCallbackProvider tools;

    public EbankAiAgentRestController(EbankAiAgent agent, ToolCallbackProvider tools) {
        this.agent = agent;
        this.tools = tools;
    }

    // Chatbot : GET /chat?query=Quels sont les comptes de Mohamed ?
    @GetMapping(value = "/chat", produces = "text/plain;charset=UTF-8")
    public String chat(@RequestParam String query,
                       @RequestParam(defaultValue = "C1") String conversationId) {
        return agent.chat(conversationId, query);
    }

    // Client MCP : outils découverts sur les serveurs MCP des micro-services
    @GetMapping("/tools")
    public List<Map<String, String>> tools() {
        return Arrays.stream(tools.getToolCallbacks())
                .map(tool -> Map.of(
                        "name", tool.getToolDefinition().name(),
                        "description", tool.getToolDefinition().description()))
                .toList();
    }

    // Client MCP : appel direct d'un outil, sans passer par le modèle
    // Ex : GET /tools/getCustomerById?args={"id":1}
    @GetMapping(value = "/tools/{name}", produces = "application/json;charset=UTF-8")
    public String callTool(@PathVariable String name, @RequestParam(defaultValue = "{}") String args) {
        ToolCallback tool = Arrays.stream(tools.getToolCallbacks())
                .filter(t -> t.getToolDefinition().name().equals(name))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Outil inconnu : " + name));
        return tool.call(args);
    }
}
