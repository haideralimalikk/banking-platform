package com.jpm.banking_platform.service;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.jpm.banking_platform.entity.OutboxEvent;
import com.jpm.banking_platform.entity.Transaction;
import com.jpm.banking_platform.event.TransactionEvent;
import com.jpm.banking_platform.repository.OutboxEventRepository;

import tools.jackson.databind.ObjectMapper;

@Service
public class OutboxService {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public OutboxService(
            OutboxEventRepository outboxEventRepository,
            ObjectMapper objectMapper) {

        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void createTransactionEvent(Transaction transaction) {

        TransactionEvent event = new TransactionEvent(
                UUID.randomUUID().toString(),
                transaction.getReference(),
                transaction.getAccount().getAccountNumber(),
                transaction.getType().name(),
                transaction.getAmount(),
                transaction.getCurrencyCode(),
                Instant.now()
        );

        String payload = objectMapper.writeValueAsString(event);

        OutboxEvent outboxEvent = new OutboxEvent(
                event.eventId(),
                event.accountNumber(),
                "TRANSACTION_COMPLETED",
                payload
        );

        outboxEventRepository.save(outboxEvent);
    }
}