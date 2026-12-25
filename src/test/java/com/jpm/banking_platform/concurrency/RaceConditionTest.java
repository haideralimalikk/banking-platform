package com.jpm.banking_platform.concurrency;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.concurrent.locks.ReentrantLock;

import static org.junit.jupiter.api.Assertions.*;

class RaceConditionTest {

    static class UnsafeBankAccount {

        private BigDecimal balance;

        public UnsafeBankAccount(BigDecimal balance) {
            this.balance = balance;
        }

        public void withdraw(BigDecimal amount) {
            balance = balance.subtract(amount);
        }

        public BigDecimal getBalance() {
            return balance;
        }
    }

    static class SynchronizedBankAccount {

        private BigDecimal balance;

        public SynchronizedBankAccount(BigDecimal balance) {
            this.balance = balance;
        }

        public synchronized void withdraw(BigDecimal amount) {
            balance = balance.subtract(amount);
        }

        public synchronized BigDecimal getBalance() {
            return balance;
        }
    }

    @Test
    void shouldDemonstrateRaceCondition() throws Exception {

        UnsafeBankAccount account = new UnsafeBankAccount(new BigDecimal("100000"));

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch startLatch = new CountDownLatch(1);

        Runnable withdrawalTask = () -> {

            try {
                startLatch.await();

                for (int i = 0; i < 10000; i++) {
                    account.withdraw(BigDecimal.ONE);
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        };

        try {
            Future<?> first = executor.submit(withdrawalTask);
            Future<?> second = executor.submit(withdrawalTask);

            startLatch.countDown();

            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);

            System.out.println("Expected balance: 80000");
            System.out.println("Actual balance: " + account.getBalance());

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldPreventRaceConditionUsingSynchronized()
            throws Exception {
        SynchronizedBankAccount account = new SynchronizedBankAccount(new BigDecimal("100000"));

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch startLatch = new CountDownLatch(1);

        Runnable withdrawalTask = () -> {
            try {
                startLatch.await();

                for (int i = 0; i < 10000; i++) {
                    account.withdraw(BigDecimal.ONE);
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        };

        try {
            Future<?> first = executor.submit(withdrawalTask);
            Future<?> second = executor.submit(withdrawalTask);

            startLatch.countDown();

            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);

            assertEquals(
                    0,
                    new BigDecimal("80000")
                            .compareTo(account.getBalance()));
        } finally {
            executor.shutdownNow();
        }

    }

    static class VolatileBankAccount {

        private volatile BigDecimal balance;

        public VolatileBankAccount(BigDecimal balance) {
            this.balance = balance;
        }

        public void withdraw(BigDecimal amount) {
            balance = balance.subtract(amount);
        }

        public BigDecimal getBalance() {
            return balance;
        }
    }

    @Test
    void shouldDemonstrateVolatileDoesNotPreventRaceCondition()
            throws Exception {
        VolatileBankAccount account = new VolatileBankAccount(new BigDecimal("100000"));

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch startLatch = new CountDownLatch(1);

        Runnable withdrawalTask = () -> {
            try {
                startLatch.await();

                for (int i = 0; i < 10000; i++) {
                    account.withdraw(BigDecimal.ONE);
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        };

        try {
            Future<?> first = executor.submit(withdrawalTask);
            Future<?> second = executor.submit(withdrawalTask);

            startLatch.countDown();

            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);

            System.out.println("Expected balance: 80000");
            System.out.println("Actual balance: " + account.getBalance());
        } finally {
            executor.shutdownNow();
        }

    }

    static class LockedBankAccount {

        private BigDecimal balance;

        private final ReentrantLock lock = new ReentrantLock();

        public LockedBankAccount(BigDecimal balance) {
            this.balance = balance;
        }

        public void withdraw(BigDecimal amount) {

            lock.lock();

            try {
                balance = balance.subtract(amount);
            } finally {
                lock.unlock();
            }
        }

        public boolean tryWithdraw(BigDecimal amount)
                throws InterruptedException {

            if (lock.tryLock(2, TimeUnit.SECONDS)) {

                try {
                    balance = balance.subtract(amount);
                    return true;
                } finally {
                    lock.unlock();
                }
            }

            return false;
        }

        public BigDecimal getBalance() {

            lock.lock();

            try {
                return balance;
            } finally {
                lock.unlock();
            }
        }
    }

    @Test
    void shouldWithdrawWhenLockIsAvailable()
            throws InterruptedException {
        LockedBankAccount account = new LockedBankAccount(new BigDecimal("1000"));
        boolean result = account.tryWithdraw(new BigDecimal("200"));
        assertTrue(result);
        assertEquals(
                0,
                new BigDecimal("800")
                        .compareTo(account.getBalance()));
    }

    @Test
    void shouldPreventRaceConditionUsingReentrantLock()
            throws Exception {
        LockedBankAccount account = new LockedBankAccount(new BigDecimal("100000"));

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch startLatch = new CountDownLatch(1);

        Runnable withdrawalTask = () -> {
            try {
                startLatch.await();

                for (int i = 0; i < 10000; i++) {
                    account.withdraw(BigDecimal.ONE);
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        };

        try {
            Future<?> first = executor.submit(withdrawalTask);
            Future<?> second = executor.submit(withdrawalTask);

            startLatch.countDown();

            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);

            assertEquals(
                    0,
                    new BigDecimal("80000")
                            .compareTo(account.getBalance()));
        } finally {
            executor.shutdownNow();
        }

    }

    @Test
    void shouldFailWithdrawalWhenLockTimesOut()
            throws Exception {

        LockedBankAccount account = new LockedBankAccount(new BigDecimal("1000"));

        ExecutorService executor = Executors.newSingleThreadExecutor();

        account.lock.lock();

        try {
            Future<Boolean> result = executor.submit(
                    () -> account.tryWithdraw(new BigDecimal("200")));

            assertFalse(result.get(5, TimeUnit.SECONDS));

            assertEquals(
                    0,
                    new BigDecimal("1000")
                            .compareTo(account.getBalance()));

        } finally {
            account.lock.unlock();
            executor.shutdownNow();
        }
    }

    static class TransactionCounter {

        private final AtomicInteger count = new AtomicInteger(0);

        public void increment() {
            count.incrementAndGet();
        }

        public int getCount() {
            return count.get();
        }
    }

    @Test
    void shouldIncrementTransactionCounterAtomically()
            throws Exception {

        TransactionCounter counter = new TransactionCounter();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        Runnable incrementTask = () -> {
            try {
                startLatch.await();

                for (int i = 0; i < 10000; i++) {
                    counter.increment();
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        };

        try {
            Future<?> first = executor.submit(incrementTask);
            Future<?> second = executor.submit(incrementTask);

            startLatch.countDown();

            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);

            assertEquals(20000, counter.getCount());

        } finally {
            executor.shutdownNow();
        }
    }

    static class AtomicBankAccount {

        private final AtomicReference<BigDecimal> balance;

        public AtomicBankAccount(BigDecimal balance) {
            this.balance = new AtomicReference<>(balance);
        }

        public void withdraw(BigDecimal amount) {
            balance.updateAndGet(
                    currentBalance -> currentBalance.subtract(amount));
        }

        public BigDecimal getBalance() {
            return balance.get();
        }
    }

    @Test
    void shouldPreventRaceConditionUsingAtomicReference()
            throws Exception {

        AtomicBankAccount account = new AtomicBankAccount(new BigDecimal("100000"));
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        Runnable withdrawalTask = () -> {
            try {
                startLatch.await();

                for (int i = 0; i < 10000; i++) {
                    account.withdraw(BigDecimal.ONE);
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        };

        try {
            Future<?> first = executor.submit(withdrawalTask);
            Future<?> second = executor.submit(withdrawalTask);

            startLatch.countDown();

            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);

            assertEquals(
                    0,
                    new BigDecimal("80000")
                            .compareTo(account.getBalance()));

        } finally {
            executor.shutdownNow();
        }
    }
}