package com.jpm.banking_platform.dto;

import java.math.BigDecimal;
import java.util.Map;

import com.jpm.banking_platform.entity.TransactionType;

public record TransactionAnalyticsResponse(

        String accountNumber,
        String currencyCode,
        BigDecimal totalDeposits,
        BigDecimal totalWithdrawals,
        BigDecimal largestDeposit,
        BigDecimal largestWithdrawal,
        int totalTransactions,
        BigDecimal averageTransactionAmount,
        Map<TransactionType, BigDecimal> totalsByType

) {
    public TransactionAnalyticsResponse {
        totalsByType = Map.copyOf(totalsByType);
    }
}