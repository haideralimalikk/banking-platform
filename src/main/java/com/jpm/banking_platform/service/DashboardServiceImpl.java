package com.jpm.banking_platform.service;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import com.jpm.banking_platform.dto.AccountResponse;
import com.jpm.banking_platform.dto.DashboardResponse;
import com.jpm.banking_platform.dto.TransactionAnalyticsResponse;
import com.jpm.banking_platform.exception.AccountNotFoundException;
import com.jpm.banking_platform.repository.AccountRepository;

@Service
public class DashboardServiceImpl implements DashboardService {

    private final AccountRepository accountRepository;
    private final TransactionAnalyticsService analyticsService;
    private final Executor executor;

    public DashboardServiceImpl(
            AccountRepository accountRepository,
            TransactionAnalyticsService analyticsService,
            @Qualifier("dashboardExecutor") Executor executor) {

        this.accountRepository = accountRepository;
        this.analyticsService = analyticsService;
        this.executor = executor;
    }

    @Override
    public CompletableFuture<DashboardResponse> getDashboard(
            String accountNumber) {

        CompletableFuture<AccountResponse> accountFuture =
                CompletableFuture.supplyAsync(
                        () -> accountRepository
                                .findByAccountNumber(accountNumber)
                                .map(AccountResponse::new)
                                .orElseThrow(() ->
                                        new AccountNotFoundException(accountNumber)),
                        executor
                );

        CompletableFuture<TransactionAnalyticsResponse> analyticsFuture =
                CompletableFuture.supplyAsync(
                        () -> analyticsService.generateAnalytics(accountNumber),
                        executor
                );

        return accountFuture.thenCombine(
                analyticsFuture,
                (account, analytics) ->
                        new DashboardResponse(account, analytics)
        );
    }
}