package com.jpm.banking_platform.event;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.support.SendResult;

import com.jpm.banking_platform.entity.OutboxEvent;
import com.jpm.banking_platform.entity.OutboxStatus;
import com.jpm.banking_platform.repository.OutboxEventRepository;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private TransactionEventProducer transactionEventProducer;

    @InjectMocks
    private OutboxPublisher outboxPublisher;

    private OutboxEvent createEvent() {

        return new OutboxEvent(
                UUID.randomUUID().toString(),
                "ACC001",
                "TRANSACTION_COMPLETED",
                "{\"type\":\"DEPOSIT\"}");
    }

    @Test
    void shouldMarkEventAsPublishedWhenKafkaSucceeds() {

        OutboxEvent event = createEvent();

        when(outboxEventRepository
                .findTop100ByStatusOrderByCreatedAtAscIdAsc(
                        OutboxStatus.PENDING))
                .thenReturn(List.of(event));

        CompletableFuture<SendResult<String, String>> future = CompletableFuture.completedFuture(null);

        when(transactionEventProducer.publish(
                event.getAggregateId(),
                event.getPayload()))
                .thenReturn(future);

        outboxPublisher.publishPendingEvents();

        assertEquals(OutboxStatus.PUBLISHED, event.getStatus());
        assertNotNull(event.getPublishedAt());
        assertEquals(0, event.getRetryCount());

        verify(outboxEventRepository).save(event);
    }

    @Test
    void shouldKeepEventPendingWhenKafkaFails() {

        OutboxEvent event = createEvent();

        when(outboxEventRepository
                .findTop100ByStatusOrderByCreatedAtAscIdAsc(
                        OutboxStatus.PENDING))
                .thenReturn(List.of(event));

        CompletableFuture<SendResult<String, String>> future = CompletableFuture.failedFuture(
                new RuntimeException("Kafka unavailable"));

        when(transactionEventProducer.publish(
                event.getAggregateId(),
                event.getPayload()))
                .thenReturn(future);

        outboxPublisher.publishPendingEvents();

        assertEquals(OutboxStatus.PENDING, event.getStatus());
        assertEquals(1, event.getRetryCount());
        assertNull(event.getPublishedAt());

        verify(outboxEventRepository).save(event);
    }

    @Test
    void shouldNotPublishWhenNoPendingEventsExist() {

        when(outboxEventRepository
                .findTop100ByStatusOrderByCreatedAtAscIdAsc(
                        OutboxStatus.PENDING))
                .thenReturn(List.of());

        outboxPublisher.publishPendingEvents();

        verifyNoInteractions(transactionEventProducer);

        verify(outboxEventRepository, never())
                .save(any(OutboxEvent.class));
    }

    @Test
    void shouldPublishPendingEventAfterKafkaRecovers() {

        OutboxEvent event = createEvent();

        when(outboxEventRepository
                .findTop100ByStatusOrderByCreatedAtAscIdAsc(
                        OutboxStatus.PENDING))
                .thenReturn(List.of(event));

        CompletableFuture<SendResult<String, String>> failedFuture = CompletableFuture.failedFuture(
                new RuntimeException("Kafka unavailable"));

        CompletableFuture<SendResult<String, String>> successfulFuture = CompletableFuture.completedFuture(null);

        when(transactionEventProducer.publish(
                event.getAggregateId(),
                event.getPayload()))
                .thenReturn(failedFuture)
                .thenReturn(successfulFuture);

        // First scheduled execution: Kafka unavailable
        outboxPublisher.publishPendingEvents();

        assertEquals(OutboxStatus.PENDING, event.getStatus());
        assertEquals(1, event.getRetryCount());
        assertNull(event.getPublishedAt());

        // Second scheduled execution: Kafka recovered
        outboxPublisher.publishPendingEvents();

        assertEquals(OutboxStatus.PUBLISHED, event.getStatus());
        assertEquals(1, event.getRetryCount());
        assertNotNull(event.getPublishedAt());

        verify(transactionEventProducer, times(2))
                .publish(event.getAggregateId(), event.getPayload());

        verify(outboxEventRepository, times(2))
                .save(event);
    }
}