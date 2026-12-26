package com.jpm.banking_platform.event;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class TransactionEventProducerTest {

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private TransactionEventProducer producer;

    @Test
    void shouldPublishTransactionEvent() {

        TransactionEvent event = new TransactionEvent(
                "EVT001",
                "TXN001",
                "ACC001",
                "DEPOSIT",
                new BigDecimal("500"),
                "GBP",
                Instant.now());

        String payload = "{\"eventId\":\"EVT001\"}";

        CompletableFuture<SendResult<String, String>> future = new CompletableFuture<>();

        when(objectMapper.writeValueAsString(event))
                .thenReturn(payload);

        when(kafkaTemplate.send(
                "transaction-events", "ACC001", payload))
                .thenReturn(future);

        var result = producer.publish(event);

        assertSame(future, result);

        verify(objectMapper).writeValueAsString(event);

        verify(kafkaTemplate).send(
                "transaction-events", "ACC001", payload);
    }

    @Test
    void shouldPropagateKafkaPublishingFailure() {

        TransactionEvent event = new TransactionEvent(
                "EVT002",
                "TXN002",
                "ACC001",
                "WITHDRAWAL",
                new BigDecimal("100"),
                "GBP",
                Instant.now());

        String payload = "{\"eventId\":\"EVT002\"}";

        RuntimeException failure = new RuntimeException("Kafka broker unavailable");

        CompletableFuture<SendResult<String, String>> future = new CompletableFuture<>();

        when(objectMapper.writeValueAsString(event))
                .thenReturn(payload);

        when(kafkaTemplate.send(
                "transaction-events", "ACC001", payload))
                .thenReturn(future);

        var result = producer.publish(event);

        future.completeExceptionally(failure);

        assertTrue(result.isCompletedExceptionally());

        CompletionException exception = assertThrows(
                CompletionException.class,
                () -> result.join());

        assertSame(failure, exception.getCause());
    }
}