package com.jpm.banking_platform.event;

import java.util.concurrent.CompletableFuture;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import tools.jackson.databind.ObjectMapper;

@Service
public class TransactionEventProducer {

    private static final String TOPIC = "transaction-events";

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public TransactionEventProducer(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper) {

        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    public CompletableFuture<SendResult<String, String>> publish(
            TransactionEvent event) {

        String payload = objectMapper.writeValueAsString(event);

        return publish(event.accountNumber(), payload);
    }

    public CompletableFuture<SendResult<String, String>> publish(
            String key,
            String payload) {

        return kafkaTemplate.send(TOPIC, key, payload);
    }
}