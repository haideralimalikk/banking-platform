package com.jpm.banking_platform.validation;

import java.util.Currency;
import java.util.Set;

public class CurrencyValidator {

    private static final Set<String> SUPPORTED_CURRENCIES =
            Set.of("GBP", "USD", "EUR");

    public static boolean isSupported(String currencyCode) {

        if (currencyCode == null || currencyCode.isBlank()) {
            return false;
        }

        try {
            Currency currency = Currency.getInstance(currencyCode);

            return SUPPORTED_CURRENCIES.contains(currency.getCurrencyCode());

        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public static int getDefaultFractionDigits(String currencyCode) {

        return Currency.getInstance(currencyCode).getDefaultFractionDigits();
    }
}