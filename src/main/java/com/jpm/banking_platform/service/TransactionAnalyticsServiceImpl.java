package com.jpm.banking_platform.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import com.jpm.banking_platform.repository.TransactionRepository;
import com.jpm.banking_platform.projection.TransactionAnalyticsProjection;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Comparator;
import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.repository.AccountRepository;
import com.jpm.banking_platform.exception.AccountNotFoundException;
import com.jpm.banking_platform.dto.TransactionAnalyticsResponse;
import org.springframework.transaction.annotation.Transactional;
import java.util.Set;
import java.util.HashSet;

import com.jpm.banking_platform.entity.Transaction;
import com.jpm.banking_platform.entity.TransactionType;

@Service
public class TransactionAnalyticsServiceImpl
        implements TransactionAnalyticsService {

    private final AccountRepository accountRepository;
    private final TransactionService transactionService;
    private final TransactionRepository transactionRepository;
    public TransactionAnalyticsServiceImpl(
            AccountRepository accountRepository,
            TransactionService transactionService,
            TransactionRepository transactionRepository) {

        this.accountRepository = accountRepository;
        this.transactionService = transactionService;
        this.transactionRepository = transactionRepository;
    }

    @Override
    public BigDecimal calculateTotalDeposits(
            List<Transaction> transactions) {

        return transactions.stream()
                .filter(t -> t.getType() == TransactionType.DEPOSIT)
                .map(t -> t.getAmount())
                .reduce(BigDecimal.ZERO, (total, amount) -> total.add(amount));
    }

    @Override
    public BigDecimal calculateTotalWithdrawals(
            List<Transaction> transactions) {

        return transactions.stream()
        .filter(t -> t.getType() == TransactionType.WITHDRAWAL)
        .map(t -> t.getAmount())
        .reduce(BigDecimal.ZERO, (total, amount) -> total.add(amount));
    }

    @Override
    public BigDecimal calculateLargestDeposit(
            List<Transaction> transactions) {

        return transactions.stream()
                .filter(t -> t.getType() == TransactionType.DEPOSIT)
                .map(t -> t.getAmount())
                .max((a, b) -> a.compareTo(b))
                .orElse(BigDecimal.ZERO);
    }

    @Override
    public BigDecimal calculateLargestWithdrawal(
            List<Transaction> transactions) {

        return transactions.stream()
                .filter(t -> t.getType() == TransactionType.WITHDRAWAL)
                .map(t -> t.getAmount())
                .max((a, b) -> a.compareTo(b))
                .orElse(BigDecimal.ZERO);
    }

    @Override
    public int calculateTotalTransactions(List<Transaction> transactions) {

        return transactions.size();
    }

    @Override
    public BigDecimal calculateAverageTransactionAmount(List<Transaction> transactions){

        if (transactions.isEmpty()) {
            return BigDecimal.ZERO;
        }

        return transactions.stream()
                .map(t -> t.getAmount())
                .reduce(BigDecimal.ZERO, (total, amount) -> total.add(amount))
                .divide(new BigDecimal(transactions.size()), 2,
                    RoundingMode.HALF_UP);
    }

    // @Override
    // public Map<TransactionType, BigDecimal> calculateTotalsByType(
    //         List<Transaction> transactions) {

    //     Map<TransactionType, BigDecimal> totals = new HashMap<>();

    //     for (Transaction transaction : transactions) {

    //         TransactionType type = transaction.getType();

    //         BigDecimal currentTotal =
    //                 totals.getOrDefault(type, BigDecimal.ZERO);

    //         totals.put(
    //                 type,
    //                 currentTotal.add(transaction.getAmount())
    //         );
    //     }

    //     return totals;
    // }

    @Override
    public Map<TransactionType, BigDecimal> calculateTotalsByType(
            List<Transaction> transactions) {

        return transactions.stream()
                .collect(Collectors.groupingBy(
                        t -> t.getType(),
                        Collectors.reducing(
                                BigDecimal.ZERO,
                                t -> t.getAmount(),
                                (a, b) -> a.add(b)
                        )
                ));
    }

    @Override
    public List<Transaction> findTopFiveTransactions(
            List<Transaction> transactions) {

        return transactions.stream()
                .sorted((a, b) -> b.getAmount().compareTo(a.getAmount()))
                .limit(5)
                .toList();
    }

    @Override
    public List<Transaction> findTopFiveTransactionsOptimized(
            List<Transaction> transactions) {

        Comparator<Integer> comparator = (a, b) -> {

            int comparison = transactions.get(a).getAmount()
                    .compareTo(transactions.get(b).getAmount());

            if (comparison != 0) {
                return comparison;
            }

            return Integer.compare(b, a);
        };

        PriorityQueue<Integer> queue =
                new PriorityQueue<>(comparator);

        for (int i = 0; i < transactions.size(); i++) {

            queue.offer(i);

            if (queue.size() > 5) {
                queue.poll();
            }
        }

        return queue.stream()
                .sorted(comparator.reversed())
                .map(i -> transactions.get(i))
                .toList();
    }

    @Override
    public Set<String> findDuplicateReferences(
            List<Transaction> transactions) {

        Set<String> seen = new HashSet<>();
        Set<String> duplicates = new HashSet<>();

        for (Transaction transaction : transactions) {

            String reference = transaction.getReference();

            if (!seen.add(reference)) {
                duplicates.add(reference);
            }
        }

        return duplicates;
    }

    // @Override
    // @Transactional(readOnly = true)
    // public TransactionAnalyticsResponse generateAnalytics(
    //         String accountNumber) {

    //     Account account = accountRepository
    //             .findByAccountNumber(accountNumber)
    //             .orElseThrow(() ->
    //                     new AccountNotFoundException(accountNumber));

    //     List<Transaction> transactions =
    //             transactionService.getTransactionsByAccountNumber(
    //                     accountNumber);

    //     return new TransactionAnalyticsResponse(
    //             accountNumber,
    //             account.getCurrencyCode(),
    //             calculateTotalDeposits(transactions),
    //             calculateTotalWithdrawals(transactions),
    //             calculateLargestDeposit(transactions),
    //             calculateLargestWithdrawal(transactions),
    //             calculateTotalTransactions(transactions),
    //             calculateAverageTransactionAmount(transactions),
    //             calculateTotalsByType(transactions)
    //     );
    // }
    
    @Override
    @Transactional(readOnly = true)
    public TransactionAnalyticsResponse generateAnalytics(
            String accountNumber) {

        Account account = accountRepository
                .findByAccountNumber(accountNumber)
                .orElseThrow(() ->
                        new AccountNotFoundException(accountNumber));

        TransactionAnalyticsProjection projection =
                transactionRepository.findAnalyticsByAccountId(
                        account.getId());

        Map<TransactionType, BigDecimal> totalsByType =
                new HashMap<>();

        if (projection.getDepositCount() > 0) {

            totalsByType.put(
                    TransactionType.DEPOSIT,
                    projection.getTotalDeposits()
            );
        }

        if (projection.getWithdrawalCount() > 0) {

            totalsByType.put(
                    TransactionType.WITHDRAWAL,
                    projection.getTotalWithdrawals()
            );
        }

        int totalTransactions =
                Math.toIntExact(projection.getTotalTransactions());

        BigDecimal averageTransactionAmount =
                totalTransactions == 0
                        ? BigDecimal.ZERO
                        : projection.getAverageTransactionAmount()
                                .setScale(2, RoundingMode.HALF_UP);

        return new TransactionAnalyticsResponse(
                accountNumber,
                account.getCurrencyCode(),
                projection.getTotalDeposits(),
                projection.getTotalWithdrawals(),
                projection.getLargestDeposit(),
                projection.getLargestWithdrawal(),
                totalTransactions,
                averageTransactionAmount,
                totalsByType
        );
    }
}