package com.jpm.banking_platform.validation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CurrencyValidatorTest {

    @Test
    void shouldAcceptSupportedCurrencies() {
        assertTrue(CurrencyValidator.isSupported("GBP"));
        assertTrue(CurrencyValidator.isSupported("USD"));
        assertTrue(CurrencyValidator.isSupported("EUR"));
    }

    @Test
    void shouldRejectUnsupportedCurrencies() {
        assertFalse(CurrencyValidator.isSupported("JPY"));
        assertFalse(CurrencyValidator.isSupported("ABC"));
    }

    @Test
    void shouldRejectNullOrBlankCurrency() {
        assertFalse(CurrencyValidator.isSupported(null));
        assertFalse(CurrencyValidator.isSupported(""));
        assertFalse(CurrencyValidator.isSupported(" "));
    }

    @Test
    void shouldReturnCorrectDecimalPlaces() {
        assertEquals(2, CurrencyValidator.getDefaultFractionDigits("GBP"));
        assertEquals(2, CurrencyValidator.getDefaultFractionDigits("USD"));
        assertEquals(2, CurrencyValidator.getDefaultFractionDigits("EUR"));
        assertEquals(3, CurrencyValidator.getDefaultFractionDigits("KWD"));
        assertEquals(0, CurrencyValidator.getDefaultFractionDigits("JPY"));
    }
}