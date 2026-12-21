package org.sid.ebankservice.events;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.nio.charset.StandardCharsets;

// L'événement part seulement après la validation de la transaction : une opération annulée n'est jamais
// analysée. L'envoi est asynchrone : si Kafka est arrêté, l'opération bancaire est quand même enregistrée.
@Component
public class BankOperationPublisher {
    public static final String TOPIC = "bank-operations";
    private static final Logger log = LoggerFactory.getLogger(BankOperationPublisher.class);
    private final StreamBridge streamBridge;

    public BankOperationPublisher(StreamBridge streamBridge) {
        this.streamBridge = streamBridge;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(BankOperationEvent event) {
        try {
            // Clé = compte : les événements d'un même compte vont dans la même partition
            streamBridge.send(TOPIC, MessageBuilder.withPayload(event)
                    .setHeader(KafkaHeaders.KEY, event.accountId().getBytes(StandardCharsets.UTF_8))
                    .build());
        } catch (RuntimeException e) {
            log.error("Événement de l'opération {} non publié dans Kafka : {}", event.operationId(), e.getMessage());
        }
    }
}
