package org.sid.ebankservice.mcp;

import org.sid.ebankservice.entities.BankAccount;
import org.sid.ebankservice.services.EbankService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

// Fonctionnalités d'ebank-service exposées aux agents IA via MCP (Streamable HTTP : /mcp)
@Component
public class EbankMcpTools {
    private final EbankService ebankService;

    public EbankMcpTools(EbankService ebankService) {
        this.ebankService = ebankService;
    }

    @Tool(description = "Retourne la liste de tous les comptes bancaires (id, date, solde, type, id du client et client)")
    public List<BankAccount> getAllBankAccounts() {
        return ebankService.getAllBankAccounts();
    }

    @Tool(description = "Retourne un compte bancaire à partir de son identifiant (UUID), avec son client")
    public BankAccount getBankAccountById(@ToolParam(description = "Identifiant du compte (UUID)") String id) {
        return ebankService.getBankAccountById(id);
    }

    @Tool(description = "Retourne les comptes bancaires d'un client à partir de l'identifiant du client")
    public List<BankAccount> getBankAccountsByCustomerId(@ToolParam(description = "Identifiant du client") Long customerId) {
        return ebankService.getBankAccountsByCustomerId(customerId);
    }
}
