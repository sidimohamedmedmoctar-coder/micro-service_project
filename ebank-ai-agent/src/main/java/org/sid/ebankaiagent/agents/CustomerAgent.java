package org.sid.ebankaiagent.agents;

import org.sid.ebankaiagent.mcp.CreditMcpClient;
import org.sid.ebankaiagent.telegram.CreditConversation;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

// Agent IA des clients (Telegram). Contrairement à EbankAiAgent, réservé au conseiller, il n'a que des outils
// limités au client associé à la discussion : l'identité est fixée par le code, pas par le modèle.
@Service
public class CustomerAgent {
    private final ChatClient chatClient;
    private final CreditMcpClient creditClient;
    private final CreditConversation conversation;
    private final ToolCallbackProvider bankTools;

    public CustomerAgent(ChatClient.Builder chatClient, ChatMemory chatMemory, CreditMcpClient creditClient,
                         CreditConversation conversation, ToolCallbackProvider bankTools) {
        this.creditClient = creditClient;
        this.conversation = conversation;
        this.bankTools = bankTools;
        this.chatClient = chatClient
                .defaultSystem("""
                        Tu es l'assistant de la banque e-bank et tu parles à un client sur Telegram.
                        Tu peux consulter ses comptes et ses demandes de crédit avec les outils disponibles.
                        Pour une nouvelle demande de crédit, recueille le montant en dirhams et la durée en mois,
                        en posant une question s'il en manque un, puis appelle prepareCreditRequest.
                        Cet outil n'enregistre rien : le bot affiche ensuite le récapitulatif, et seul le client
                        peut confirmer. N'annonce jamais qu'une demande est déposée ou acceptée de toi-même.
                        N'invente aucun montant, compte ni statut. Réponds brièvement, sans mise en forme Markdown.
                        """)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
    }

    public String chat(String chatId, Long customerId, String query) {
        return chatClient.prompt(query)
                .tools(new CustomerTools(chatId, customerId))
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, "telegram-" + chatId))
                .call().content();
    }

    // Outils créés pour chaque message, liés à une seule discussion
    class CustomerTools {
        private final String chatId;
        private final Long customerId;

        CustomerTools(String chatId, Long customerId) {
            this.chatId = chatId;
            this.customerId = customerId;
        }

        @Tool(description = "Prépare une demande de crédit à faire confirmer par le client. N'enregistre rien")
        public String prepareCreditRequest(@ToolParam(description = "Montant en dirhams") BigDecimal amount,
                                           @ToolParam(description = "Durée en mois") int durationMonths) {
            conversation.prepare(chatId, amount, durationMonths);
            return "Demande préparée. Le bot affiche maintenant le récapitulatif avec les boutons Confirmer et Annuler.";
        }

        @Tool(description = "Retourne les demandes de crédit du client et leur statut")
        public List<CreditMcpClient.CreditRequest> getMyCreditRequests() {
            return creditClient.myRequests(chatId);
        }

        @Tool(description = "Retourne les comptes bancaires du client et leur solde")
        public String getMyBankAccounts() {
            if (customerId == null) {
                return "Aucun compte bancaire n'est rattaché à ce client.";
            }
            ToolCallback tool = Arrays.stream(bankTools.getToolCallbacks())
                    .filter(t -> t.getToolDefinition().name().equals("getBankAccountsByCustomerId"))
                    .findFirst().orElseThrow();
            return tool.call("{\"customerId\":" + customerId + "}");
        }
    }
}
