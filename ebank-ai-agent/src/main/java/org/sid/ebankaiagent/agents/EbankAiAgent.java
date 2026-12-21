package org.sid.ebankaiagent.agents;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Service;

// Agent IA du conseiller : un modèle OpenAI (via Spring AI) qui utilise, grâce au client MCP,
// les outils exposés par customer-service et ebank-service, avec une mémoire de conversation.
// Il voit tous les clients : il est réservé au conseiller. Les clients passent par CustomerAgent (Telegram).
@Service
public class EbankAiAgent {
    private final ChatClient chatClient;

    public EbankAiAgent(ChatClient.Builder chatClient, ToolCallbackProvider tools, ChatMemory chatMemory) {
        this.chatClient = chatClient
                .defaultSystem("""
                        Tu es l'assistant virtuel de la banque e-bank.
                        Tu réponds aux questions sur les clients et sur leurs comptes bancaires en utilisant
                        les outils disponibles : ils interrogent en temps réel les micro-services de la banque.
                        N'invente jamais de client, de compte ni de montant : si une information n'est pas
                        disponible, dis-le. Réponds dans la langue de l'utilisateur, de façon claire et concise.
                        """)
                .defaultTools(tools)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
    }

    // Conversation par défaut "C1", comme dans l'exemple du professeur
    public String chat(String query) {
        return chat("C1", query);
    }

    // Chaque conversation (conseiller connecté, salon Discord) a sa propre mémoire
    public String chat(String conversationId, String query) {
        return chatClient.prompt(query)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                .call().content();
    }
}
