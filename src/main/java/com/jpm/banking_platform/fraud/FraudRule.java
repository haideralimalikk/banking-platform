package com.jpm.banking_platform.fraud;

public interface FraudRule {

    boolean isFraudulent(FraudContext context);

    FraudReason getReason();
}