package com.jpm.banking_platform.event;

import java.util.List;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.jpm.banking_platform.entity.OutboxEvent;
import com.jpm.banking_platform.entity.OutboxStatus;
import com.jpm.banking_platform.repository.OutboxEventRepository;

@Component
@ConditionalOnProperty(
        name = "outbox.publisher.enabled",
        havingValue = "true"
)
public class OutboxPublisher {

    private static final Logger log =
            LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxEventRepository outboxEventRepository;
    private final TransactionEventProducer transactionEventProducer;

    public OutboxPublisher(
            OutboxEventRepository outboxEventRepository,
            TransactionEventProducer transactionEventProducer) {

        this.outboxEventRepository = outboxEventRepository;
        this.transactionEventProducer = transactionEventProducer;
    }

    @Scheduled(fixedDelayString = "${outbox.publisher.fixed-delay:5000}")
    public void publishPendingEvents() {

        List<OutboxEvent> events = outboxEventRepository
                .findTop100ByStatusOrderByCreatedAtAscIdAsc(
                        OutboxStatus.PENDING
                );

        for (OutboxEvent event : events) {

            try {
                transactionEventProducer.publish(
                        event.getAggregateId(),
                        event.getPayload()
                ).get(10, TimeUnit.SECONDS);

            } catch (InterruptedException exception) {

                Thread.currentThread().interrupt();
                return;

            } catch (Exception exception) {

                event.incrementRetryCount();
                outboxEventRepository.save(event);

                log.warn(
                        "Failed to publish outbox event {}. Retry count: {}",
                        event.getEventId(),
                        event.getRetryCount(),
                        exception
                );

                return;
            }

            event.markPublished();
            outboxEventRepository.save(event);

            log.info(
                    "Successfully published outbox event {}",
                    event.getEventId()
            );
        }
    }
}