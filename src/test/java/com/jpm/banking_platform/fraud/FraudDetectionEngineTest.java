package com.jpm.banking_platform.fraud;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FraudDetectionEngineTest {

    @Mock
    private FraudRule firstRule;

    @Mock
    private FraudRule secondRule;

    private final FraudContext context = new FraudContext(
        "ACC001",
        "ACC002",
        "GBP",
        new BigDecimal("5000")
    );

    @Test
    void shouldFlagWhenAnyRuleDetectsFraud() {

        when(firstRule.isFraudulent(context)).thenReturn(false);
        when(secondRule.isFraudulent(context)).thenReturn(true);

        FraudDetectionEngine engine =
            new FraudDetectionEngine(List.of(firstRule, secondRule));

        assertTrue(engine.isFraudulent(context));
    }

    @Test
    void shouldNotFlagWhenAllRulesPass() {

        when(firstRule.isFraudulent(context)).thenReturn(false);
        when(secondRule.isFraudulent(context)).thenReturn(false);

        FraudDetectionEngine engine =
            new FraudDetectionEngine(List.of(firstRule, secondRule));

        assertFalse(engine.isFraudulent(context));
    }

    @Test
    void shouldShortCircuitWhenFirstRuleDetectsFraud() {

        when(firstRule.isFraudulent(context)).thenReturn(true);

        FraudDetectionEngine engine =
            new FraudDetectionEngine(List.of(firstRule, secondRule));

        assertTrue(engine.isFraudulent(context));

        verifyNoInteractions(secondRule);
    }

    @Test
    void shouldNotFlagWhenNoRulesExist() {

        FraudDetectionEngine engine =
            new FraudDetectionEngine(List.of());

        assertFalse(engine.isFraudulent(context));
    }

    @Test
    void shouldReturnAllTriggeredFraudReasons() {

        when(firstRule.isFraudulent(context)).thenReturn(true);
        when(secondRule.isFraudulent(context)).thenReturn(true);

        when(firstRule.getReason())
            .thenReturn(FraudReason.LARGE_TRANSACTION);

        when(secondRule.getReason())
            .thenReturn(FraudReason.DAILY_LIMIT_EXCEEDED);

        FraudDetectionEngine engine =
            new FraudDetectionEngine(List.of(firstRule, secondRule));

        FraudDetectionResult result = engine.evaluate(context);

        assertTrue(result.isFraudulent());

        assertEquals(
            List.of(
                FraudReason.LARGE_TRANSACTION,
                FraudReason.DAILY_LIMIT_EXCEEDED
            ),
            result.reasons()
        );

        verify(firstRule).isFraudulent(context);
        verify(secondRule).isFraudulent(context);
    }

    @Test
    void shouldReturnEmptyReasonsWhenAllRulesPass() {

        when(firstRule.isFraudulent(context)).thenReturn(false);
        when(secondRule.isFraudulent(context)).thenReturn(false);

        FraudDetectionEngine engine =
            new FraudDetectionEngine(List.of(firstRule, secondRule));

        FraudDetectionResult result = engine.evaluate(context);

        assertFalse(result.isFraudulent());
        assertTrue(result.reasons().isEmpty());

        verify(firstRule, never()).getReason();
        verify(secondRule, never()).getReason();
    }

    @Test
    void shouldReturnImmutableFraudReasons() {

        FraudDetectionResult result = new FraudDetectionResult(
            List.of(FraudReason.LARGE_TRANSACTION)
        );

        assertThrows(
            UnsupportedOperationException.class,
            () -> result.reasons().add(
                FraudReason.DAILY_LIMIT_EXCEEDED
            )
        );
    }
}