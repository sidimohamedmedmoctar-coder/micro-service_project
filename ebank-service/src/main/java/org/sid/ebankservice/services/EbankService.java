package org.sid.ebankservice.services;

import org.sid.ebankservice.clients.CustomerRestClient;
import org.sid.ebankservice.entities.BankAccount;
import org.sid.ebankservice.repositories.BankAccountRepository;
import org.sid.ebankservice.entities.AccountOperation;
import org.sid.ebankservice.entities.OperationType;
import org.sid.ebankservice.events.BankOperationEvent;
import org.sid.ebankservice.repositories.AccountOperationRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class EbankService {
    private BankAccountRepository bankAccountRepository;
    private CustomerRestClient customerRestClient;
    private AccountOperationRepository operationRepository;
    private ApplicationEventPublisher eventPublisher;

    public EbankService(BankAccountRepository bankAccountRepository, CustomerRestClient customerRestClient,
                        AccountOperationRepository operationRepository, ApplicationEventPublisher eventPublisher) {
        this.bankAccountRepository = bankAccountRepository;
        this.customerRestClient = customerRestClient;
        this.operationRepository = operationRepository;
        this.eventPublisher = eventPublisher;
    }
    public List<BankAccount> getAllBankAccounts(){
        List<BankAccount> bankAccounts = bankAccountRepository.findAll();
        bankAccounts.forEach(this::addCustomer);
        return bankAccounts;
    }
    public BankAccount getBankAccountById(String id){
        BankAccount bankAccount = bankAccountRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Compte introuvable"));
        addCustomer(bankAccount);
        return bankAccount;
    }
    public List<BankAccount> getBankAccountsByCustomerId(Long customerId){
        List<BankAccount> bankAccounts = bankAccountRepository.findByCustomerId(customerId);
        bankAccounts.forEach(this::addCustomer);
        return bankAccounts;
    }
    public BankAccount save(BankAccount bankAccount){
        bankAccount.setId(UUID.randomUUID().toString());
        bankAccount.setDate(new Date());
        return bankAccountRepository.save(bankAccount);
    }

    public List<AccountOperation> getOperations(String accountId){
        return operationRepository.findByAccountIdOrderByDateDesc(accountId);
    }
    // Enregistre l'opération et met à jour le solde ; l'événement Kafka part après la transaction
    @Transactional
    public AccountOperation addOperation(String accountId, OperationType type, double amount, String description){
        // Montant arrondi au centime
        double value = Math.round(amount * 100) / 100.0;
        if (type == null || !(value > 0) || value > 1_000_000_000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Type (DEBIT ou CREDIT) et montant positif obligatoires");
        }
        BankAccount account = bankAccountRepository.findForUpdate(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Compte introuvable"));
        if (type == OperationType.DEBIT && account.getBalance() < value) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Solde insuffisant");
        }
        double balance = account.getBalance() + (type == OperationType.DEBIT ? -value : value);
        account.setBalance(Math.round(balance * 100) / 100.0);
        AccountOperation operation = operationRepository.save(AccountOperation.builder()
                .id(UUID.randomUUID().toString()).accountId(accountId).date(new Date()).type(type)
                .amount(value).balanceAfter(account.getBalance()).description(description).build());
        eventPublisher.publishEvent(new BankOperationEvent(operation.getId(), accountId, account.getCustomerId(),
                type.name(), value, account.getBalance(), operation.getDate().getTime()));
        return operation;
    }
    // Récupère le client du compte auprès de customer-service (OpenFeign)
    private void addCustomer(BankAccount bankAccount){
        bankAccount.setCustomer(customerRestClient.findCustomerById(bankAccount.getCustomerId()));
    }

}
