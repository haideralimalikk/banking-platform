package com.jpm.banking_platform.event;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionEvent(
        String eventId,
        String transactionReference,
        String accountNumber,
        String type,
        BigDecimal amount,
        String currencyCode,
        Instant timestamp
) {}