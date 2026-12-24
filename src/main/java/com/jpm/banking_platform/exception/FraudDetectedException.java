package com.jpm.banking_platform.exception;

import java.util.List;

import com.jpm.banking_platform.fraud.FraudReason;

public class FraudDetectedException extends RuntimeException {

    private final List<FraudReason> reasons;

    public FraudDetectedException(List<FraudReason> reasons) {
        super("Transfer rejected by fraud detection system");
        this.reasons = List.copyOf(reasons);
    }

    public List<FraudReason> getReasons() {
        return reasons;
    }
}