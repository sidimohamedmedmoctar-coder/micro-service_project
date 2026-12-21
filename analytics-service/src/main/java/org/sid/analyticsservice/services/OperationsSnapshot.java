package org.sid.analyticsservice.services;

import org.sid.analyticsservice.streams.OperationStats;

import java.time.Instant;
import java.util.List;

// Statistiques des opérations sur les dernières minutes : total, détail par compte et évolution
public record OperationsSnapshot(int minutes, boolean ready, OperationStats total,
                                 List<AccountStats> accounts, List<Point> timeline) {

    public record AccountStats(String accountId, OperationStats stats) {
    }

    public record Point(Instant start, double debitTotal, double creditTotal, long operations) {
    }
}
