package org.sid.analyticsservice.clients;

import java.util.Map;

public record CreditStats(long total, long pending, long accepted, long rejected,
                          Double averageDecisionSeconds, Map<String, Long> byChannel) {
}
