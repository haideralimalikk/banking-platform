package com.jpm.banking_platform.fraud;

import java.util.List;

public record FraudDetectionResult(
        List<FraudReason> reasons
) {

    public FraudDetectionResult {
        reasons = List.copyOf(reasons);
    }

    public boolean isFraudulent() {
        return !reasons.isEmpty();
    }
}