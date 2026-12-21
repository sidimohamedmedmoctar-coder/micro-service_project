package org.sid.ebankservice.events;

// Événement publié dans le topic Kafka bank-operations après l'enregistrement d'une opération
public record BankOperationEvent(String operationId, String accountId, long customerId, String type,
                                 double amount, double balanceAfter, long timestamp) {
}
