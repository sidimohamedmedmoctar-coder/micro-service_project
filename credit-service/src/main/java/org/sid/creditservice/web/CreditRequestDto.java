package org.sid.creditservice.web;

import org.sid.creditservice.entities.Channel;
import org.sid.creditservice.entities.CreditRequest;
import org.sid.creditservice.entities.CreditStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record CreditRequestDto(String reference, String customerName, String customerUsername, Long customerId,
                               BigDecimal amount, int durationMonths, Channel channel, CreditStatus status,
                               String statusLabel, Instant createdAt, Instant decidedAt, String decidedBy,
                               String decisionReason) {

    public static CreditRequestDto from(CreditRequest r) {
        return new CreditRequestDto(r.getReference(), r.getOwner().fullName(), r.getOwner().username(),
                r.getOwner().customerId(), r.getAmount(), r.getDurationMonths(), r.getChannel(), r.getStatus(),
                r.getStatus().getLabel(), r.getCreatedAt(), r.getDecidedAt(), r.getDecidedBy(), r.getDecisionReason());
    }
}
