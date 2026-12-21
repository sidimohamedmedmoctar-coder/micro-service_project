package org.sid.analyticsservice.streams;

import org.sid.analyticsservice.events.BankOperationEvent;

// Indicateurs cumulés d'un compte sur une période (customerId vaut 0 pour un total sur plusieurs clients)
public record OperationStats(long customerId, long operations, long debits, long credits,
                             double debitTotal, double creditTotal) {

    public static OperationStats empty() {
        return new OperationStats(0, 0, 0, 0, 0, 0);
    }

    public OperationStats add(BankOperationEvent event) {
        boolean debit = "DEBIT".equals(event.type());
        return new OperationStats(event.customerId(), operations + 1,
                debits + (debit ? 1 : 0), credits + (debit ? 0 : 1),
                debitTotal + (debit ? event.amount() : 0), creditTotal + (debit ? 0 : event.amount()));
    }

    public OperationStats merge(OperationStats other) {
        return new OperationStats(customerId == other.customerId ? customerId : 0, operations + other.operations,
                debits + other.debits, credits + other.credits,
                debitTotal + other.debitTotal, creditTotal + other.creditTotal);
    }
}
