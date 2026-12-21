package org.sid.ebankservice.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import lombok.*;

import java.util.Date;

// Opération (débit ou crédit) enregistrée sur un compte
@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AccountOperation {
    @Id
    private String id;
    private String accountId;
    private Date date;
    @Enumerated(EnumType.STRING)
    private OperationType type;
    private double amount;
    private double balanceAfter;
    private String description;
}
