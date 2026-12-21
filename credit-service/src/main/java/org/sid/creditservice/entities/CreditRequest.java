package org.sid.creditservice.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
public class CreditRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true)
    private String reference;
    @Embedded
    private CustomerIdentity owner;
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;
    private int durationMonths;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    private Channel channel;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    private CreditStatus status = CreditStatus.PENDING;
    @Column(nullable = false)
    private Instant createdAt;
    private Instant decidedAt;
    private String decidedBy;
    @Column(length = 500)
    private String decisionReason;
    // Identifiant de la confirmation Telegram : un double envoi ne crée pas deux demandes
    @Column(unique = true)
    private String confirmationId;
    // Verrou optimiste : deux conseillers ne peuvent pas décider en même temps
    @Version
    private long version;

    protected CreditRequest() {
    }

    public CreditRequest(String reference, CustomerIdentity owner, BigDecimal amount, int durationMonths,
                         Channel channel, String confirmationId) {
        this.reference = reference;
        this.owner = owner;
        this.amount = amount;
        this.durationMonths = durationMonths;
        this.channel = channel;
        this.confirmationId = confirmationId;
        this.createdAt = Instant.now();
    }

    public void decide(CreditStatus decision, String reason, String advisor) {
        this.status = decision;
        this.decisionReason = reason;
        this.decidedBy = advisor;
        this.decidedAt = Instant.now();
    }

    public String getReference() { return reference; }
    public CustomerIdentity getOwner() { return owner; }
    public BigDecimal getAmount() { return amount; }
    public int getDurationMonths() { return durationMonths; }
    public Channel getChannel() { return channel; }
    public CreditStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDecidedAt() { return decidedAt; }
    public String getDecidedBy() { return decidedBy; }
    public String getDecisionReason() { return decisionReason; }
}
