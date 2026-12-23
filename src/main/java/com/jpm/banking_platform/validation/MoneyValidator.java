package com.jpm.banking_platform.validation;

import java.math.BigDecimal;
import java.util.Currency;

public class MoneyValidator {

    public static boolean hasValidPrecision(
            BigDecimal amount,
            String currencyCode) {

        if (amount == null || currencyCode == null) {
            return false;
        }

        try {
            Currency currency = Currency.getInstance(currencyCode);

            int allowedDecimalPlaces = currency.getDefaultFractionDigits();

            return amount.scale() <= allowedDecimalPlaces;

        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}