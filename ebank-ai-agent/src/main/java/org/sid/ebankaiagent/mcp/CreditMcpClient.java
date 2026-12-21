package org.sid.ebankaiagent.mcp;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.client.transport.customizer.McpSyncHttpClientRequestCustomizer;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// Client du serveur MCP de credit-service. Il est séparé des outils donnés au modèle : c'est le code du bot
// qui fournit l'identifiant de la discussion Telegram, le modèle ne peut donc pas agir pour un autre client.
@Component
public class CreditMcpClient {
    private final String url;
    private final McpSyncHttpClientRequestCustomizer bearerToken;
    private final JsonMapper json;
    private McpSyncClient client;

    public CreditMcpClient(@Value("${credit.mcp.url}") String url,
                           McpSyncHttpClientRequestCustomizer bearerToken, JsonMapper json) {
        this.url = url;
        this.bearerToken = bearerToken;
        this.json = json;
    }

    public record LinkedCustomer(boolean linked, String fullName, Long customerId) {
    }

    public record CreditRequest(String reference, BigDecimal amount, int durationMonths, String channel,
                                String status, String statusLabel, Instant createdAt, String decisionReason) {
    }

    public LinkedCustomer link(String code, String chatId) {
        return json.treeToValue(call("linkTelegramAccount", Map.of("code", code, "chatId", chatId)), LinkedCustomer.class);
    }

    public LinkedCustomer linkedCustomer(String chatId) {
        return json.treeToValue(call("getLinkedCustomer", Map.of("chatId", chatId)), LinkedCustomer.class);
    }

    // Vérifie les règles de credit-service sans rien enregistrer
    public void check(BigDecimal amount, int durationMonths) {
        call("checkCreditRequest", Map.of("amount", amount, "durationMonths", durationMonths));
    }

    public CreditRequest submit(String chatId, BigDecimal amount, int durationMonths, String confirmationId) {
        return json.treeToValue(call("submitCreditRequest", Map.of("chatId", chatId, "amount", amount,
                "durationMonths", durationMonths, "confirmationId", confirmationId)), CreditRequest.class);
    }

    public List<CreditRequest> myRequests(String chatId) {
        return Arrays.asList(json.treeToValue(call("getMyCreditRequests", Map.of("chatId", chatId)), CreditRequest[].class));
    }

    private synchronized JsonNode call(String tool, Map<String, Object> arguments) {
        McpSchema.CallToolResult result;
        try {
            if (client == null) {
                client = McpClient.sync(HttpClientStreamableHttpTransport.builder(url)
                                .connectTimeout(Duration.ofSeconds(3))
                                .httpRequestCustomizer(bearerToken).build())
                        .clientInfo(new McpSchema.Implementation("ebank-ai-agent-credit", "1.0.0"))
                        .requestTimeout(Duration.ofSeconds(10)).initializationTimeout(Duration.ofSeconds(10))
                        .build();
            }
            result = client.callTool(new McpSchema.CallToolRequest(tool, arguments));
        } catch (RuntimeException e) {
            // Service arrêté ou redémarré : une nouvelle connexion sera ouverte au prochain appel
            stop();
            throw e;
        }
        String text = result.content().stream()
                .filter(McpSchema.TextContent.class::isInstance)
                .map(content -> ((McpSchema.TextContent) content).text())
                .collect(Collectors.joining());
        if (Boolean.TRUE.equals(result.isError())) {
            throw new CreditToolException(text);
        }
        return json.readTree(text);
    }

    @PreDestroy
    public synchronized void stop() {
        if (client != null) {
            client.close();
            client = null;
        }
    }
}
