package com.jpm.banking_platform.projection;

import java.math.BigDecimal;

public interface TransactionAnalyticsProjection {

    BigDecimal getTotalDeposits();

    BigDecimal getTotalWithdrawals();

    BigDecimal getLargestDeposit();

    BigDecimal getLargestWithdrawal();

    Long getDepositCount();

    Long getWithdrawalCount();

    Long getTotalTransactions();

    BigDecimal getAverageTransactionAmount();
}