package com.jpm.banking_platform.fraud.rules;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

import com.jpm.banking_platform.config.FraudProperties;
import com.jpm.banking_platform.entity.TransactionType;
import com.jpm.banking_platform.fraud.FraudContext;
import com.jpm.banking_platform.repository.TransactionRepository;

@ExtendWith(MockitoExtension.class)
class DailyTransferLimitRuleTest {

    @Mock
    private TransactionRepository transactionRepository;

    private DailyTransferLimitRule rule;
    private FraudContext context;

    private final Clock clock = Clock.fixed(
        Instant.parse("2026-12-24T12:00:00Z"),
        ZoneOffset.UTC
    );

    private final LocalDateTime startOfDay =
        LocalDateTime.of(2026, 12, 24, 0, 0);

    private final LocalDateTime endOfDay =
        LocalDateTime.of(2026, 12, 25, 0, 0);

    @BeforeEach
    void setUp() {

        FraudProperties properties = new FraudProperties();
        properties.setDailyTransferLimit(new BigDecimal("20000"));

        rule = new DailyTransferLimitRule(
            transactionRepository,
            properties,
            clock
        );

        context = new FraudContext(
            "ACC001",
            "ACC002",
            "GBP",
            new BigDecimal("5000")
        );
    }

    private void mockDailyTotal(String amount) {

        when(transactionRepository.sumTransactionAmounts(
            eq("ACC001"),
            eq(TransactionType.WITHDRAWAL),
            eq(startOfDay),
            eq(endOfDay)
        )).thenReturn(new BigDecimal(amount));
    }

    @Test
    void shouldNotFlagWhenNoPreviousTransactions() {

        mockDailyTotal("0");

        boolean result = rule.isFraudulent(context);

        assertFalse(result);
    }

    @Test
    void shouldNotFlagWhenBelowDailyLimit() {

        mockDailyTotal("14999.99");

        boolean result = rule.isFraudulent(context);

        assertFalse(result);
    }

    @Test
    void shouldNotFlagWhenExactlyAtDailyLimit() {

        mockDailyTotal("15000");

        boolean result = rule.isFraudulent(context);

        assertFalse(result);
    }

    @Test
    void shouldFlagWhenJustAboveDailyLimit() {

        mockDailyTotal("15000.01");

        boolean result = rule.isFraudulent(context);

        assertTrue(result);
    }

    @Test
    void shouldFlagWhenDailyLimitIsExceeded() {

        mockDailyTotal("16000");

        boolean result = rule.isFraudulent(context);

        assertTrue(result);
    }

    @Test
    void shouldRespectConfiguredDailyLimit() {

        FraudProperties properties = new FraudProperties();
        properties.setDailyTransferLimit(new BigDecimal("10000"));

        DailyTransferLimitRule customRule =
            new DailyTransferLimitRule(
                transactionRepository,
                properties,
                clock
            );

        mockDailyTotal("6000");

        boolean result = customRule.isFraudulent(context);

        assertTrue(result);
    }
}