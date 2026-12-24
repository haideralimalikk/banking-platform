package com.jpm.banking_platform.fraud;

import java.math.BigDecimal;

public record FraudContext(
    String sourceAccountNumber,
    String destinationAccountNumber,
    String currencyCode,
    BigDecimal amount
) {
}