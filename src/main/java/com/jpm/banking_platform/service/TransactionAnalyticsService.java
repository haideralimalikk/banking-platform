package com.jpm.banking_platform.service;

import java.math.BigDecimal;
import java.util.List;

import com.jpm.banking_platform.entity.Transaction;
import java.util.Map;
import java.util.Set;
import com.jpm.banking_platform.dto.TransactionAnalyticsResponse;
import com.jpm.banking_platform.entity.TransactionType;

public interface TransactionAnalyticsService {

    BigDecimal calculateTotalDeposits(List<Transaction> transactions);
    BigDecimal calculateTotalWithdrawals(List<Transaction> transactions);
    BigDecimal calculateLargestDeposit(List<Transaction> transactions);
    BigDecimal calculateLargestWithdrawal(List<Transaction> transactions);
    int calculateTotalTransactions(List<Transaction> transactions);

    BigDecimal calculateAverageTransactionAmount(
            List<Transaction> transactions);

    Map<TransactionType, BigDecimal> calculateTotalsByType(
        List<Transaction> transactions);      
        
    List<Transaction> findTopFiveTransactions(List<Transaction> transactions);
    List<Transaction> findTopFiveTransactionsOptimized(List<Transaction> transactions);
    Set<String> findDuplicateReferences(List<Transaction> transactions);
    TransactionAnalyticsResponse generateAnalytics(String accountNumber);
}