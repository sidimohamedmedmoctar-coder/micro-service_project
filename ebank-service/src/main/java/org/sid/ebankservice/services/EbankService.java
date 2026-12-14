package org.sid.ebankservice.services;

import org.sid.ebankservice.clients.CustomerRestClient;
import org.sid.ebankservice.entities.BankAccount;
import org.sid.ebankservice.repositories.BankAccountRepository;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class EbankService {
    private BankAccountRepository bankAccountRepository;
    private CustomerRestClient customerRestClient;


    public EbankService(BankAccountRepository bankAccountRepository, CustomerRestClient customerRestClient) {
        this.bankAccountRepository = bankAccountRepository;
        this.customerRestClient = customerRestClient;
    }
    public List<BankAccount> getAllBankAccounts(){
        List<BankAccount> bankAccounts = bankAccountRepository.findAll();
        bankAccounts.forEach(this::addCustomer);
        return bankAccounts;
    }
    public BankAccount getBankAccountById(String id){
        BankAccount bankAccount = bankAccountRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Account not found"));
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

    // Récupère le client du compte auprès de customer-service (OpenFeign)
    private void addCustomer(BankAccount bankAccount){
        bankAccount.setCustomer(customerRestClient.findCustomerById(bankAccount.getCustomerId()));
    }

}
