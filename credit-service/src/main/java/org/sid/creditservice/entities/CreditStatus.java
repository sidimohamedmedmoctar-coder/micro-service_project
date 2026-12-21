package org.sid.creditservice.entities;

public enum CreditStatus {
    PENDING("En attente"), ACCEPTED("Acceptée"), REJECTED("Refusée");

    private final String label;

    CreditStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
