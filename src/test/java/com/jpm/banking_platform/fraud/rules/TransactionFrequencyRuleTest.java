package com.jpm.banking_platform.fraud.rules;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import com.jpm.banking_platform.config.FraudProperties;
import com.jpm.banking_platform.entity.TransactionType;
import com.jpm.banking_platform.fraud.FraudContext;
import com.jpm.banking_platform.repository.TransactionRepository;

@ExtendWith(MockitoExtension.class)
class TransactionFrequencyRuleTest {

    @Mock
    private TransactionRepository transactionRepository;

    private TransactionFrequencyRule rule;
    private FraudContext context;

    private final Clock clock = Clock.fixed(
        Instant.parse("2026-12-24T12:00:00Z"),
        ZoneOffset.UTC
    );

    @BeforeEach
    void setUp() {
        FraudProperties properties = new FraudProperties();
        properties.setMaxTransactionsPerMinute(5);

        rule = new TransactionFrequencyRule(
            transactionRepository, properties, clock
        );

        context = new FraudContext(
            "ACC001",
            "ACC002",
            "GBP",
            new BigDecimal("500")
        );
    }

    @Test
    void shouldNotFlagWhenNoPreviousTransactions() {

        // Arrange
        when(transactionRepository
            .countByAccount_AccountNumberAndTypeAndTimestampGreaterThanEqual(
                eq("ACC001"),
                eq(TransactionType.WITHDRAWAL),
                eq(LocalDateTime.of(2026, 12, 24, 11, 59, 0))
            )).thenReturn(0L);

        // Act
        boolean result = rule.isFraudulent(context);

        // Assert
        assertFalse(result);
    }

    @Test
    void shouldNotFlagWhenBelowThreshold() {

        // Arrange
        when(transactionRepository
            .countByAccount_AccountNumberAndTypeAndTimestampGreaterThanEqual(
                eq("ACC001"),
                eq(TransactionType.WITHDRAWAL),
                eq(LocalDateTime.of(2026, 12, 24, 11, 59, 0))
            )).thenReturn(3L);

        // Act
        boolean result = rule.isFraudulent(context);

        // Assert
        assertFalse(result);
    }

    @Test
    void shouldFlagWhenThresholdIsReached() {

        // Arrange
        when(transactionRepository
            .countByAccount_AccountNumberAndTypeAndTimestampGreaterThanEqual(
                eq("ACC001"),
                eq(TransactionType.WITHDRAWAL),
                eq(LocalDateTime.of(2026, 12, 24, 11, 59, 0))
            )).thenReturn(4L);

        // Act
        boolean result = rule.isFraudulent(context);

        // Assert
        assertTrue(result);
    }

    @Test
    void shouldFlagWhenThresholdIsExceeded() {

        // Arrange
        when(transactionRepository
            .countByAccount_AccountNumberAndTypeAndTimestampGreaterThanEqual(
                eq("ACC001"),
                eq(TransactionType.WITHDRAWAL),
                eq(LocalDateTime.of(2026, 12, 24, 11, 59, 0))
            )).thenReturn(5L);

        // Act
        boolean result = rule.isFraudulent(context);

        // Assert
        assertTrue(result);
    }

    @Test
    void shouldRespectConfiguredFrequencyLimit() {

        FraudProperties properties = new FraudProperties();
        properties.setMaxTransactionsPerMinute(3);

        rule = new TransactionFrequencyRule(
            transactionRepository, properties, clock
        );

        // Arrange
        when(transactionRepository
            .countByAccount_AccountNumberAndTypeAndTimestampGreaterThanEqual(
                eq("ACC001"),
                eq(TransactionType.WITHDRAWAL),
                eq(LocalDateTime.of(2026, 12, 24, 11, 59, 0))
            )).thenReturn(2L);

        // Act
        boolean result = rule.isFraudulent(context);

        // Assert
        assertTrue(result);
    }
}