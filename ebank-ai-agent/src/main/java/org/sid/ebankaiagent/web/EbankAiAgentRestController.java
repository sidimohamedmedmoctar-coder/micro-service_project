package org.sid.ebankaiagent.web;

import org.sid.ebankaiagent.agents.EbankAiAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.springframework.http.HttpStatus.NOT_FOUND;

// L'agent donne accès à tous les clients de la banque : il est réservé au conseiller
@RestController
@PreAuthorize("hasRole('CONSEILLER')")
public class EbankAiAgentRestController {
    private static final Logger log = LoggerFactory.getLogger(EbankAiAgentRestController.class);
    private final EbankAiAgent agent;
    private final ToolCallbackProvider tools;

    public EbankAiAgentRestController(EbankAiAgent agent, ToolCallbackProvider tools) {
        this.agent = agent;
        this.tools = tools;
    }

    // Chatbot : GET /chat?query=Quels+sont+les+comptes+de+Mohamed
    // La mémoire de conversation est propre à chaque conseiller.
    // En cas d'erreur (clé OpenAI absente ou invalide, quota dépassé, réseau...), la cause est renvoyée
    // en texte au lieu de la page d'erreur 500 générique
    @GetMapping(value = "/chat", produces = "text/plain;charset=UTF-8")
    public ResponseEntity<String> chat(@RequestParam String query,
                                       @RequestParam(defaultValue = "C1") String conversationId,
                                       Authentication user) {
        try {
            return ResponseEntity.ok(agent.chat(user.getName() + "-" + conversationId, query));
        } catch (RuntimeException e) {
            log.error("Erreur de l'agent IA", e);
            Throwable cause = NestedExceptionUtils.getMostSpecificCause(e);
            return ResponseEntity.internalServerError()
                    .body("Erreur de l'agent IA : " + cause.getClass().getSimpleName() + " : " + cause.getMessage());
        }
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
