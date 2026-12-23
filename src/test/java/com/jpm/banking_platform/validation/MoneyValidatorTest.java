package com.jpm.banking_platform.validation;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class MoneyValidatorTest {

    @Test
    void shouldAcceptValidGbpAmounts() {
        assertTrue(MoneyValidator.hasValidPrecision(
                new BigDecimal("100"), "GBP"));

        assertTrue(MoneyValidator.hasValidPrecision(
                new BigDecimal("100.50"), "GBP"));

        assertTrue(MoneyValidator.hasValidPrecision(
                new BigDecimal("100.5"), "GBP"));
    }

    @Test
    void shouldRejectAmountsWithExcessivePrecision() {
        assertFalse(MoneyValidator.hasValidPrecision(
                new BigDecimal("100.555"), "GBP"));
    }

    @Test
    void shouldHandleDifferentCurrencyPrecision() {
        assertTrue(MoneyValidator.hasValidPrecision(
                new BigDecimal("100"), "JPY"));

        assertTrue(MoneyValidator.hasValidPrecision(
                new BigDecimal("100.555"), "KWD"));

        assertFalse(MoneyValidator.hasValidPrecision(
                new BigDecimal("100.50"), "JPY"));
    }

    @Test
    void shouldRejectNullValues() {
        assertFalse(MoneyValidator.hasValidPrecision(null, "GBP"));

        assertFalse(MoneyValidator.hasValidPrecision(
                new BigDecimal("100"), null));
    }

    @Test
    void shouldRejectInvalidCurrency() {
        assertFalse(MoneyValidator.hasValidPrecision(
                new BigDecimal("100"), "ABC"));
    }
}