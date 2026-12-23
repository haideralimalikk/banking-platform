package com.jpm.banking_platform.repository;

import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.jpm.banking_platform.projection.TransactionAnalyticsProjection;

import org.springframework.data.jpa.repository.JpaRepository;

import com.jpm.banking_platform.entity.Transaction;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    List<Transaction> findByAccountId(Long accountId);

    @Query(value = """
    SELECT
        COALESCE(SUM(CASE WHEN type = 'DEPOSIT'
            THEN amount ELSE 0 END), 0) AS totalDeposits,

        COALESCE(SUM(CASE WHEN type = 'WITHDRAWAL'
            THEN amount ELSE 0 END), 0) AS totalWithdrawals,

        COALESCE(MAX(CASE WHEN type = 'DEPOSIT'
            THEN amount END), 0) AS largestDeposit,

        COALESCE(MAX(CASE WHEN type = 'WITHDRAWAL'
            THEN amount END), 0) AS largestWithdrawal,

        COUNT(*) AS totalTransactions,

        COALESCE(AVG(amount), 0) AS averageTransactionAmount,

        COUNT(CASE WHEN type = 'DEPOSIT'
            THEN 1 END) AS depositCount,

        COUNT(CASE WHEN type = 'WITHDRAWAL'
            THEN 1 END) AS withdrawalCount

    FROM transactions
    WHERE account_id = :accountId
    """, nativeQuery = true)
    TransactionAnalyticsProjection findAnalyticsByAccountId(
            @Param("accountId") Long accountId);
}