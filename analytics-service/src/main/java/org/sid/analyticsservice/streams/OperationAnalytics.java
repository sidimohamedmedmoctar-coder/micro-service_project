package org.sid.analyticsservice.streams;

import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.common.utils.Bytes;
import org.apache.kafka.streams.kstream.Grouped;
import org.apache.kafka.streams.kstream.KStream;
import org.apache.kafka.streams.kstream.Materialized;
import org.apache.kafka.streams.kstream.TimeWindows;
import org.apache.kafka.streams.state.WindowStore;
import org.sid.analyticsservice.events.BankOperationEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.support.serializer.JacksonJsonSerde;

import java.time.Duration;
import java.util.function.Consumer;

// Data analytics temps réel : statistiques par compte et par fenêtre d'une minute.
// Le résultat est conservé 24 h dans le state store "operation-stats", lu par AnalyticsService.
@Configuration
public class OperationAnalytics {
    public static final String STORE = "operation-stats";
    public static final Duration WINDOW = Duration.ofMinutes(1);
    public static final Duration RETENTION = Duration.ofDays(1).plusHours(1);

    @Bean
    public Consumer<KStream<String, BankOperationEvent>> countOperations() {
        return events -> events
                .groupBy((key, event) -> event.accountId(),
                        Grouped.with(Serdes.String(), new JacksonJsonSerde<>(BankOperationEvent.class)))
                .windowedBy(TimeWindows.ofSizeWithNoGrace(WINDOW))
                .aggregate(OperationStats::empty,
                        (accountId, event, stats) -> stats.add(event),
                        Materialized.<String, OperationStats, WindowStore<Bytes, byte[]>>as(STORE)
                                .withKeySerde(Serdes.String())
                                .withValueSerde(new JacksonJsonSerde<>(OperationStats.class))
                                .withRetention(RETENTION));
    }
}
