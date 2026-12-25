package com.jpm.banking_platform.concurrency;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CompletableFutureTest {

    @Test
    void shouldRetrieveAccountBalanceAsynchronously() {

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            CompletableFuture<BigDecimal> balanceFuture = CompletableFuture.supplyAsync(
                    () -> new BigDecimal("5000"),
                    executor);

            BigDecimal balance = balanceFuture.join();

            assertEquals(new BigDecimal("5000"), balance);

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldCalculateInterestAsynchronously() {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            CompletableFuture<BigDecimal> interestFuture = CompletableFuture.supplyAsync(
                    () -> new BigDecimal("5000"),
                    executor).thenApply(
                            balance -> balance.multiply(
                                    new BigDecimal("0.05")));
            BigDecimal interest = interestFuture.join();

            assertEquals(
                    0,
                    new BigDecimal("250").compareTo(interest));

        } finally {
            executor.shutdownNow();
        }
        // Your implementation
    }

    private CompletableFuture<String> findAccountNumber(
            Long customerId, ExecutorService executor) {

        return CompletableFuture.supplyAsync(
                () -> "ACC001",
                executor);
    }

    private CompletableFuture<BigDecimal> findAccountBalance(
            String accountNumber, ExecutorService executor) {

        return CompletableFuture.supplyAsync(
                () -> new BigDecimal("5000"),
                executor);
    }

    @Test
    void shouldChainDependentAsynchronousOperations() {

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            CompletableFuture<BigDecimal> balanceFuture = findAccountNumber(1L, executor)
                    .thenCompose(accountNumber -> findAccountBalance(
                            accountNumber, executor));

            BigDecimal balance = balanceFuture.join();

            assertEquals(new BigDecimal("5000"), balance);

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldCombineIndependentAccountBalances() {

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            CompletableFuture<BigDecimal> currentBalance = CompletableFuture.supplyAsync(
                    () -> new BigDecimal("5000"),
                    executor);

            CompletableFuture<BigDecimal> savingsBalance = CompletableFuture.supplyAsync(
                    () -> new BigDecimal("8000"),
                    executor);

            CompletableFuture<BigDecimal> totalBalance = currentBalance.thenCombine(
                    savingsBalance,
                    (current, savings) -> current.add(savings));

            assertEquals(
                    0,
                    new BigDecimal("13000")
                            .compareTo(totalBalance.join()));

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldRetrieveDashboardDataConcurrently() {

        ExecutorService executor = Executors.newFixedThreadPool(3);

        try {
            CompletableFuture<BigDecimal> balanceFuture = CompletableFuture.supplyAsync(
                    () -> new BigDecimal("5000"),
                    executor);

            CompletableFuture<BigDecimal> depositsFuture = CompletableFuture.supplyAsync(
                    () -> new BigDecimal("12000"),
                    executor);

            CompletableFuture<BigDecimal> withdrawalsFuture = CompletableFuture.supplyAsync(
                    () -> new BigDecimal("7000"),
                    executor);

            CompletableFuture<Void> allFutures = CompletableFuture.allOf(
                    balanceFuture,
                    depositsFuture,
                    withdrawalsFuture);

            allFutures.join();

            assertEquals(new BigDecimal("5000"),
                    balanceFuture.join());

            assertEquals(new BigDecimal("12000"),
                    depositsFuture.join());

            assertEquals(new BigDecimal("7000"),
                    withdrawalsFuture.join());

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldRecoverFromAsynchronousFailure() {

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            CompletableFuture<String> riskFuture = CompletableFuture.<String>supplyAsync(
                    () -> {
                        throw new IllegalStateException(
                                "Fraud service unavailable");
                    },
                    executor).exceptionally(exception -> "UNAVAILABLE");

            String riskStatus = riskFuture.join();

            assertEquals("UNAVAILABLE", riskStatus);

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldTimeoutWhenOperationTakesTooLong() {

        CompletableFuture<String> riskFuture = new CompletableFuture<>();

        riskFuture.orTimeout(200, TimeUnit.MILLISECONDS);

        CompletionException exception = assertThrows(
                CompletionException.class,
                () -> riskFuture.join());

        assertInstanceOf(
                TimeoutException.class,
                exception.getCause());
    }

    @Test
    void shouldExecuteNotificationAsynchronously() {

        ExecutorService executor = Executors.newFixedThreadPool(2);

        AtomicBoolean notificationSent = new AtomicBoolean(false);

        try {
            CompletableFuture<Void> notificationFuture = CompletableFuture.runAsync(
                    () -> notificationSent.set(true),
                    executor);

            notificationFuture.join();

            assertTrue(notificationSent.get());

        } finally {
            executor.shutdownNow();
        }
    }
}