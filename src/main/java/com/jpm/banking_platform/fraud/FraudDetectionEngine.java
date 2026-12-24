package com.jpm.banking_platform.fraud;

import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class FraudDetectionEngine {

    private final List<FraudRule> rules;
    public FraudDetectionEngine(List<FraudRule> rules) {
        this.rules = rules;
    }
    public boolean isFraudulent(FraudContext context) {
        return rules.stream().anyMatch(rule -> rule.isFraudulent(context));
    }

    public FraudDetectionResult evaluate(FraudContext context) {

        List<FraudReason> reasons = rules.stream()
            .filter(rule -> rule.isFraudulent(context))
            .map(rule -> rule.getReason())
            .toList();

        return new FraudDetectionResult(reasons);
    }
}
