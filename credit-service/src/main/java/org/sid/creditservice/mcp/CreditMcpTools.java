package org.sid.creditservice.mcp;

import org.sid.creditservice.entities.Channel;
import org.sid.creditservice.entities.CustomerIdentity;
import org.sid.creditservice.services.CreditService;
import org.sid.creditservice.services.TelegramLinkService;
import org.sid.creditservice.web.CreditRequestDto;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

// Outils MCP du crédit (Streamable HTTP : /mcp), réservés au compte de service du chatbot.
// chatId est fourni par le code du bot, à partir du message Telegram reçu : le modèle ne le choisit jamais.
// Le propriétaire de la demande est l'identité Keycloak associée à cette discussion.
@Component
public class CreditMcpTools {
    private final CreditService creditService;
    private final TelegramLinkService linkService;

    public CreditMcpTools(CreditService creditService, TelegramLinkService linkService) {
        this.creditService = creditService;
        this.linkService = linkService;
    }

    public record LinkedCustomer(boolean linked, String fullName, Long customerId) {
    }

    @Tool(description = "Associe une discussion Telegram à un client E-Bank grâce au code généré dans Angular")
    public LinkedCustomer linkTelegramAccount(@ToolParam(description = "Code affiché dans Angular") String code,
                                              @ToolParam(description = "Identifiant de la discussion Telegram") String chatId) {
        return linked(linkService.link(code, chatId).getOwner());
    }

    @Tool(description = "Indique quel client E-Bank est associé à une discussion Telegram")
    public LinkedCustomer getLinkedCustomer(@ToolParam(description = "Identifiant de la discussion Telegram") String chatId) {
        return linkService.findByChat(chatId).map(link -> linked(link.getOwner()))
                .orElse(new LinkedCustomer(false, null, null));
    }

    @Tool(description = "Vérifie le montant et la durée d'un crédit sans rien enregistrer")
    public String checkCreditRequest(@ToolParam(description = "Montant en dirhams") BigDecimal amount,
                                     @ToolParam(description = "Durée en mois") Integer durationMonths) {
        creditService.validate(amount, durationMonths);
        return "OK";
    }

    @Tool(description = "Dépose une demande de crédit après la confirmation explicite du client et renvoie sa référence")
    public CreditRequestDto submitCreditRequest(@ToolParam(description = "Identifiant de la discussion Telegram") String chatId,
                                                @ToolParam(description = "Montant en dirhams") BigDecimal amount,
                                                @ToolParam(description = "Durée en mois") Integer durationMonths,
                                                @ToolParam(description = "Identifiant unique de la confirmation") String confirmationId) {
        return CreditRequestDto.from(creditService.submit(linkService.requireOwner(chatId), amount, durationMonths,
                Channel.TELEGRAM, confirmationId));
    }

    // Extension « Suivi des demandes via Telegram »
    @Tool(description = "Retourne les demandes de crédit du client associé à la discussion Telegram, avec leur statut")
    public List<CreditRequestDto> getMyCreditRequests(@ToolParam(description = "Identifiant de la discussion Telegram") String chatId) {
        return creditService.findByOwner(linkService.requireOwner(chatId).userId()).stream()
                .map(CreditRequestDto::from).toList();
    }

    private LinkedCustomer linked(CustomerIdentity owner) {
        return new LinkedCustomer(true, owner.fullName(), owner.customerId());
    }
}
