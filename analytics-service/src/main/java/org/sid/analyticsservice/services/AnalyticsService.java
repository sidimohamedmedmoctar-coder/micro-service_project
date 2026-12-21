package org.sid.analyticsservice.services;

import org.apache.kafka.streams.KeyValue;
import org.apache.kafka.streams.errors.InvalidStateStoreException;
import org.apache.kafka.streams.kstream.Windowed;
import org.apache.kafka.streams.state.KeyValueIterator;
import org.apache.kafka.streams.state.QueryableStoreTypes;
import org.apache.kafka.streams.state.ReadOnlyWindowStore;
import org.sid.analyticsservice.streams.OperationAnalytics;
import org.sid.analyticsservice.streams.OperationStats;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.stream.binder.kafka.streams.InteractiveQueryService;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
public class AnalyticsService {
    private static final Logger log = LoggerFactory.getLogger(AnalyticsService.class);
    private final InteractiveQueryService queryService;

    public AnalyticsService(InteractiveQueryService queryService) {
        this.queryService = queryService;
    }

    public OperationsSnapshot snapshot(int minutes) {
        // Au-delà d'une heure, l'évolution est regroupée par heure pour rester lisible
        long bucket = (minutes <= 60 ? OperationAnalytics.WINDOW : Duration.ofHours(1)).toMillis();
        Instant now = Instant.now();
        long window = OperationAnalytics.WINDOW.toMillis();
        // Première fenêtre de la période : la minute en cours compte pour une
        Instant from = Instant.ofEpochMilli((now.toEpochMilli() / window - minutes + 1) * window);

        Map<String, OperationStats> byAccount = new HashMap<>();
        TreeMap<Long, OperationStats> byTime = new TreeMap<>();
        for (long t = from.toEpochMilli() / bucket * bucket; t <= now.toEpochMilli(); t += bucket) {
            byTime.put(t, OperationStats.empty());
        }
        boolean ready = true;
        try {
            ReadOnlyWindowStore<String, OperationStats> store =
                    queryService.getQueryableStore(OperationAnalytics.STORE, QueryableStoreTypes.windowStore());
            try (KeyValueIterator<Windowed<String>, OperationStats> iterator = store.fetchAll(from, now)) {
                while (iterator.hasNext()) {
                    KeyValue<Windowed<String>, OperationStats> next = iterator.next();
                    byAccount.merge(next.key.key(), next.value, OperationStats::merge);
                    byTime.merge(next.key.window().start() / bucket * bucket, next.value, OperationStats::merge);
                }
            }
        } catch (InvalidStateStoreException | IllegalStateException e) {
            // Kafka Streams démarre ou se rééquilibre : le tableau de bord l'indique et réessaie
            log.debug("State store indisponible : {}", e.getMessage());
            ready = false;
        }
        OperationStats total = byAccount.values().stream().reduce(OperationStats.empty(), OperationStats::merge);
        List<OperationsSnapshot.AccountStats> accounts = byAccount.entrySet().stream()
                .map(e -> new OperationsSnapshot.AccountStats(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingLong((OperationsSnapshot.AccountStats a) -> a.stats().operations()).reversed()
                        .thenComparing(OperationsSnapshot.AccountStats::accountId))
                .toList();
        List<OperationsSnapshot.Point> timeline = new ArrayList<>();
        byTime.forEach((start, s) -> timeline.add(new OperationsSnapshot.Point(
                Instant.ofEpochMilli(start), s.debitTotal(), s.creditTotal(), s.operations())));
        return new OperationsSnapshot(minutes, ready, total, accounts, timeline);
    }
}
