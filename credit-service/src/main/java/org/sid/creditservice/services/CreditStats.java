package org.sid.creditservice.services;

import org.sid.creditservice.entities.Channel;

import java.util.Map;

// averageDecisionSeconds est null tant qu'aucune demande de la période n'a été traitée
public record CreditStats(long total, long pending, long accepted, long rejected,
                          Double averageDecisionSeconds, Map<Channel, Long> byChannel) {
}
