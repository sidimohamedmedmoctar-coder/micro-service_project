package org.sid.analyticsservice.events;

// Événement publié par ebank-service après l'enregistrement d'une opération (type : DEBIT ou CREDIT)
public record BankOperationEvent(String operationId, String accountId, long customerId, String type,
                                 double amount, double balanceAfter, long timestamp) {
}
