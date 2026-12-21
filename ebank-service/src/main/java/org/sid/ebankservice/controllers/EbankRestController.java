package org.sid.ebankservice.controllers;

import org.sid.ebankservice.entities.AccountOperation;
import org.sid.ebankservice.entities.BankAccount;
import org.sid.ebankservice.entities.OperationType;
import org.sid.ebankservice.security.AccountAccess;
import org.sid.ebankservice.services.EbankService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class EbankRestController {
    private EbankService ebankService;

    public EbankRestController(EbankService ebankService) {
        this.ebankService = ebankService;
    }

    public record NewOperation(OperationType type, double amount, String description) {
    }

    @GetMapping("/accounts")
    @PreAuthorize("hasRole('CONSEILLER')")
    public List<BankAccount> getAllBankAccounts(){
        return ebankService.getAllBankAccounts();
    }

    // Comptes du client connecté : son identifiant vient du jeton Keycloak
    @GetMapping("/accounts/mine")
    @PreAuthorize("hasRole('CLIENT')")
    public List<BankAccount> getMyBankAccounts(@AuthenticationPrincipal Jwt jwt){
        Long customerId = AccountAccess.customerId(jwt);
        return customerId == null ? List.of() : ebankService.getBankAccountsByCustomerId(customerId);
    }

    @GetMapping("/accounts/{id}")
    @PreAuthorize("hasRole('CONSEILLER') or (hasRole('CLIENT') and @accountAccess.isOwner(authentication, #id))")
    public BankAccount getBankAccountById(@PathVariable String id){
        return ebankService.getBankAccountById(id);
    }

    @PostMapping("/accounts")
    @PreAuthorize("hasRole('CONSEILLER')")
    public BankAccount save(@RequestBody BankAccount bankAccount){
        return ebankService.save(bankAccount);
    }

    @GetMapping("/accounts/{id}/operations")
    @PreAuthorize("hasRole('CONSEILLER') or (hasRole('CLIENT') and @accountAccess.isOwner(authentication, #id))")
    public List<AccountOperation> getOperations(@PathVariable String id){
        return ebankService.getOperations(id);
    }

    // Seul le conseiller enregistre des opérations (dépôt ou retrait au guichet)
    @PostMapping("/accounts/{id}/operations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CONSEILLER')")
    public AccountOperation addOperation(@PathVariable String id, @RequestBody NewOperation operation){
        return ebankService.addOperation(id, operation.type(), operation.amount(), operation.description());
    }
}
