package com.jpm.banking_platform.config;
import java.math.BigDecimal;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Component
@Validated
@ConfigurationProperties(prefix = "fraud")
public class FraudProperties {
    
    @NotNull
    @Positive
    private BigDecimal largeTransactionThreshold;

    @Min(1)
    private int maxTransactionsPerMinute;

    @NotNull
    @Positive
    private BigDecimal dailyTransferLimit;

    public BigDecimal getLargeTransactionThreshold() {
        return largeTransactionThreshold;
    }

    public void setLargeTransactionThreshold(
            BigDecimal largeTransactionThreshold) {
        this.largeTransactionThreshold = largeTransactionThreshold;
    }

    public int getMaxTransactionsPerMinute() {
        return maxTransactionsPerMinute;
    }

    public void setMaxTransactionsPerMinute(int maxTransactionsPerMinute) {
        this.maxTransactionsPerMinute = maxTransactionsPerMinute;
    }

    public BigDecimal getDailyTransferLimit() {
        return dailyTransferLimit;
    }

    public void setDailyTransferLimit(BigDecimal dailyTransferLimit) {
        this.dailyTransferLimit = dailyTransferLimit;
    }
}
