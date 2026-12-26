
package com.jpm.banking_platform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.eq;
import com.jpm.banking_platform.fraud.FraudDetectionEngine;
import com.jpm.banking_platform.fraud.FraudDetectionResult;
import com.jpm.banking_platform.fraud.FraudContext;
import com.jpm.banking_platform.fraud.FraudReason;
import com.jpm.banking_platform.exception.FraudDetectedException;
import static org.mockito.Mockito.lenient;
import java.util.List;

import static org.mockito.Mockito.lenient;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import com.jpm.banking_platform.entity.IdempotencyRecord;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import com.jpm.banking_platform.repository.IdempotencyRecordRepository;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.entity.AccountType;
import com.jpm.banking_platform.entity.Customer;
import com.jpm.banking_platform.entity.Transaction;
import com.jpm.banking_platform.entity.TransactionType;
import com.jpm.banking_platform.exception.AccountNotFoundException;
import com.jpm.banking_platform.exception.IdempotencyConflictException;
import com.jpm.banking_platform.repository.AccountRepository;
import com.jpm.banking_platform.repository.TransactionRepository;

@ExtendWith(MockitoExtension.class)
class TransactionServiceImplTest {

        @Mock
        private FraudDetectionEngine fraudDetectionEngine;

        @Mock
        private AccountRepository accountRepository;

        @Mock
        private TransactionRepository transactionRepository;

        @Mock
        private OutboxService outboxService;

        @Mock
        private IdempotencyRecordRepository idempotencyRecordRepository;

        @InjectMocks
        private TransactionServiceImpl transactionService;

        @BeforeEach
        void setUpFraudDetection() {

                lenient().when(
                                fraudDetectionEngine.evaluate(any(FraudContext.class))).thenReturn(
                                                new FraudDetectionResult(List.of()));

                lenient().when(transactionRepository.save(any(Transaction.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));
        }

        @Test
        void shouldReturnOriginalTransactionsWhenTransferUsesSameIdempotencyKey() {

                String idempotencyKey = "transfer-test-001";

                IdempotencyRecord existingRecord = mock(IdempotencyRecord.class);

                when(existingRecord.getSourceAccountNumber())
                                .thenReturn("1111111111111111");

                when(existingRecord.getDestinationAccountNumber())
                                .thenReturn("2222222222222222");

                when(existingRecord.getAmount())
                                .thenReturn(new BigDecimal("100.00"));

                when(existingRecord.getSourceTransactionId())
                                .thenReturn(1L);

                when(existingRecord.getDestinationTransactionId())
                                .thenReturn(2L);

                Transaction originalWithdrawal = mock(Transaction.class);
                Transaction originalDeposit = mock(Transaction.class);

                when(transactionRepository.findById(1L))
                                .thenReturn(Optional.of(originalWithdrawal));

                when(transactionRepository.findById(2L))
                                .thenReturn(Optional.of(originalDeposit));

                when(idempotencyRecordRepository.reserveIdempotencyKey(
                                idempotencyKey,
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("100.00"))).thenReturn(0);

                when(idempotencyRecordRepository.findByIdempotencyKeyForUpdate(idempotencyKey))
                                .thenReturn(Optional.of(existingRecord));

                var transactions = transactionService.transfer(
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("100.00"),
                                idempotencyKey);

                assertEquals(2, transactions.size());

                assertSame(originalWithdrawal, transactions.get(0));
                assertSame(originalDeposit, transactions.get(1));

                // No new transactions should be created.
                verify(transactionRepository, never()).save(any(Transaction.class));

                // No account balances should be accessed or changed.
                verify(accountRepository, never())
                                .findByAccountNumberForUpdate(anyString());

                // No new idempotency record should be created.
                verify(idempotencyRecordRepository, never())
                                .save(any(IdempotencyRecord.class));
        }

        @Test
        void shouldDepositMoneySuccessfully() {

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account account = new Account(
                                "1234567890123456",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                account.setBalance(new BigDecimal("500.00"));

                when(accountRepository.findByAccountNumberForUpdate("1234567890123456"))
                                .thenReturn(Optional.of(account));

                when(transactionRepository.save(any(Transaction.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                Transaction transaction = transactionService.deposit(
                                "1234567890123456",
                                new BigDecimal("100.00"));

                assertEquals(new BigDecimal("600.00"), account.getBalance());
                assertEquals(TransactionType.DEPOSIT, transaction.getType());
                assertEquals(new BigDecimal("100.00"), transaction.getAmount());
                assertEquals("GBP", transaction.getCurrencyCode());

                verify(transactionRepository, times(1)).save(any(Transaction.class));
        }

        @Test
        void shouldWithdrawMoneySuccessfully() {

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account account = new Account(
                                "1234567890123456",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                account.setBalance(new BigDecimal("500.00"));

                when(accountRepository.findByAccountNumberForUpdate("1234567890123456"))
                                .thenReturn(Optional.of(account));

                Transaction transaction = transactionService.withdraw(
                                "1234567890123456",
                                new BigDecimal("150.00"));

                assertEquals(new BigDecimal("350.00"), account.getBalance());
                assertEquals(TransactionType.WITHDRAWAL, transaction.getType());
                assertEquals(new BigDecimal("150.00"), transaction.getAmount());
                assertEquals("GBP", transaction.getCurrencyCode());

                verify(transactionRepository, times(1)).save(any(Transaction.class));
        }

        @Test
        void shouldRejectWithdrawalWhenBalanceIsInsufficient() {

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account account = new Account(
                                "1234567890123456",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                account.setBalance(new BigDecimal("100.00"));

                when(accountRepository.findByAccountNumberForUpdate("1234567890123456"))
                                .thenReturn(Optional.of(account));

                assertThrows(IllegalArgumentException.class, () -> transactionService.withdraw(
                                "1234567890123456",
                                new BigDecimal("150.00")));

                assertEquals(new BigDecimal("100.00"), account.getBalance());

                verify(transactionRepository, never()).save(any(Transaction.class));
        }

        @Test
        void shouldRejectZeroAmountDeposit() {

                assertThrows(IllegalArgumentException.class, () -> transactionService.deposit(
                                "1234567890123456",
                                BigDecimal.ZERO));

                verify(accountRepository, never())
                                .findByAccountNumberForUpdate(anyString());

                verify(transactionRepository, never()).save(any(Transaction.class));
        }

        @Test
        void shouldRejectNegativeAmountDeposit() {

                assertThrows(IllegalArgumentException.class, () -> transactionService.deposit(
                                "1234567890123456",
                                new BigDecimal("-100.00")));

                verify(accountRepository, never())
                                .findByAccountNumberForUpdate(anyString());

                verify(transactionRepository, never()).save(any(Transaction.class));
        }

        @Test
        void shouldRejectNegativeAmountWithdrawal() {

                assertThrows(IllegalArgumentException.class, () -> transactionService.withdraw(
                                "1234567890123456",
                                new BigDecimal("-50.00")));

                verify(accountRepository, never())
                                .findByAccountNumberForUpdate(anyString());

                verify(transactionRepository, never()).save(any(Transaction.class));
        }

        @Test
        void shouldThrowExceptionWhenDepositingIntoNonexistentAccount() {

                assertThrows(AccountNotFoundException.class, () -> transactionService.deposit(
                                "9999999999999999",
                                new BigDecimal("100.00")));

                verify(transactionRepository, never()).save(any(Transaction.class));
        }

        @Test
        void shouldThrowExceptionWhenWithdrawingFromNonexistentAccount() {

                assertThrows(AccountNotFoundException.class, () -> transactionService.withdraw(
                                "9999999999999999",
                                new BigDecimal("100.00")));

                verify(transactionRepository, never()).save(any(Transaction.class));
        }

        @Test
        void shouldRejectDepositWithInvalidMonetaryPrecision() {

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account account = new Account(
                                "1234567890123456",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                account.setBalance(new BigDecimal("500.00"));

                when(accountRepository.findByAccountNumberForUpdate("1234567890123456"))
                                .thenReturn(Optional.of(account));

                assertThrows(IllegalArgumentException.class, () -> transactionService.deposit(
                                "1234567890123456",
                                new BigDecimal("100.999")));

                assertEquals(new BigDecimal("500.00"), account.getBalance());

                verify(transactionRepository, never()).save(any(Transaction.class));
        }

        @Test
        void shouldRejectWithdrawalWithInvalidMonetaryPrecision() {

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account account = new Account(
                                "1234567890123456",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                account.setBalance(new BigDecimal("500.00"));

                when(accountRepository.findByAccountNumberForUpdate("1234567890123456"))
                                .thenReturn(Optional.of(account));

                assertThrows(IllegalArgumentException.class, () -> transactionService.withdraw(
                                "1234567890123456",
                                new BigDecimal("100.999")));

                assertEquals(new BigDecimal("500.00"), account.getBalance());

                verify(transactionRepository, never()).save(any(Transaction.class));
        }

        @Test
        void shouldNotCompleteDepositWhenTransactionSavingFails() {

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account account = new Account(
                                "1234567890123456",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                account.setBalance(new BigDecimal("500.00"));

                when(accountRepository.findByAccountNumberForUpdate("1234567890123456"))
                                .thenReturn(Optional.of(account));

                when(transactionRepository.save(any(Transaction.class)))
                                .thenThrow(new RuntimeException("Database error"));

                assertThrows(RuntimeException.class, () -> transactionService.deposit(
                                "1234567890123456",
                                new BigDecimal("100.00")));

                verify(transactionRepository, times(1)).save(any(Transaction.class));
        }

        @Test
        void shouldRejectNullDepositAmount() {

                assertThrows(IllegalArgumentException.class, () -> transactionService.deposit(
                                "1234567890123456",
                                null));

                verify(accountRepository, never())
                                .findByAccountNumberForUpdate(anyString());

                verify(transactionRepository, never()).save(any(Transaction.class));
        }

        @Test
        void shouldRejectNullWithdrawalAmount() {

                assertThrows(IllegalArgumentException.class, () -> transactionService.withdraw(
                                "1234567890123456",
                                null));

                verify(accountRepository, never())
                                .findByAccountNumberForUpdate(anyString());

                verify(transactionRepository, never()).save(any(Transaction.class));
        }

        @Test
        void shouldGenerateUniqueReferenceForDeposit() {

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account account = new Account(
                                "1234567890123456",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                account.setBalance(new BigDecimal("500.00"));

                when(accountRepository.findByAccountNumberForUpdate("1234567890123456"))
                                .thenReturn(Optional.of(account));

                Transaction firstTransaction = transactionService.deposit(
                                "1234567890123456",
                                new BigDecimal("100.00"));

                Transaction secondTransaction = transactionService.deposit(
                                "1234567890123456",
                                new BigDecimal("50.00"));

                assertNotNull(firstTransaction.getReference());
                assertNotNull(secondTransaction.getReference());

                assertNotEquals(
                                firstTransaction.getReference(),
                                secondTransaction.getReference());
        }

        @Test
        void shouldGenerateTimestampForDeposit() {

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account account = new Account(
                                "1234567890123456",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                account.setBalance(new BigDecimal("500.00"));

                when(accountRepository.findByAccountNumberForUpdate("1234567890123456"))
                                .thenReturn(Optional.of(account));

                LocalDateTime beforeDeposit = LocalDateTime.now();

                Transaction transaction = transactionService.deposit(
                                "1234567890123456",
                                new BigDecimal("100.00"));

                LocalDateTime afterDeposit = LocalDateTime.now();

                assertNotNull(transaction.getTimestamp());
                assertFalse(transaction.getTimestamp().isBefore(beforeDeposit));
                assertFalse(transaction.getTimestamp().isAfter(afterDeposit));
        }

        @Test
        void shouldSetCorrectDescriptionForWithdrawal() {

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account account = new Account(
                                "1234567890123456",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                account.setBalance(new BigDecimal("500.00"));

                when(accountRepository.findByAccountNumberForUpdate("1234567890123456"))
                                .thenReturn(Optional.of(account));

                Transaction transaction = transactionService.withdraw(
                                "1234567890123456",
                                new BigDecimal("100.00"));

                assertEquals("Money withdrawn", transaction.getDescription());
                assertEquals(TransactionType.WITHDRAWAL, transaction.getType());
        }

        @Test
        void shouldAssociateDepositWithCorrectAccount() {

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account account = new Account(
                                "1234567890123456",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                account.setBalance(new BigDecimal("500.00"));

                when(accountRepository.findByAccountNumberForUpdate("1234567890123456"))
                                .thenReturn(Optional.of(account));

                Transaction transaction = transactionService.deposit(
                                "1234567890123456",
                                new BigDecimal("100.00"));

                assertSame(account, transaction.getAccount());
                assertEquals(
                                "1234567890123456",
                                transaction.getAccount().getAccountNumber());
        }

        @Test
        void shouldTransferMoneySuccessfully() {

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account sourceAccount = new Account(
                                "1111111111111111",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                Account destinationAccount = new Account(
                                "2222222222222222",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                sourceAccount.setBalance(new BigDecimal("500.00"));
                destinationAccount.setBalance(new BigDecimal("200.00"));

                stubNewReservation(
                                "transfer-test-001",
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("100.00"));

                when(accountRepository.findByAccountNumberForUpdate(
                                "1111111111111111"))
                                .thenReturn(Optional.of(sourceAccount));

                when(accountRepository.findByAccountNumberForUpdate(
                                "2222222222222222"))
                                .thenReturn(Optional.of(destinationAccount));

                when(transactionRepository.save(any(Transaction.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                var transactions = transactionService.transfer(
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("100.00"),
                                "transfer-test-001");

                // Check account balances
                assertEquals(new BigDecimal("400.00"), sourceAccount.getBalance());
                assertEquals(new BigDecimal("300.00"), destinationAccount.getBalance());

                // Check both transaction records
                assertEquals(2, transactions.size());

                assertEquals(
                                TransactionType.WITHDRAWAL,
                                transactions.get(0).getType());

                assertEquals(
                                TransactionType.DEPOSIT,
                                transactions.get(1).getType());

                assertEquals(
                                new BigDecimal("100.00"),
                                transactions.get(0).getAmount());

                assertEquals(
                                new BigDecimal("100.00"),
                                transactions.get(1).getAmount());

                // Verify both transactions were saved
                verify(transactionRepository, times(2))
                                .save(any(Transaction.class));
        }

        @Test
        void shouldRejectTransferWhenSourceAccountHasInsufficientBalance() {

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account sourceAccount = new Account(
                                "1111111111111111",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                Account destinationAccount = new Account(
                                "2222222222222222",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                sourceAccount.setBalance(new BigDecimal("50.00"));
                destinationAccount.setBalance(new BigDecimal("200.00"));

                stubNewReservation(
                                "transfer-test-001",
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("100.00"));

                when(accountRepository.findByAccountNumberForUpdate(
                                "1111111111111111"))
                                .thenReturn(Optional.of(sourceAccount));

                when(accountRepository.findByAccountNumberForUpdate(
                                "2222222222222222"))
                                .thenReturn(Optional.of(destinationAccount));

                assertThrows(IllegalArgumentException.class, () -> transactionService.transfer(
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("100.00"),
                                "transfer-test-001"));

                // Neither account should change
                assertEquals(new BigDecimal("50.00"), sourceAccount.getBalance());
                assertEquals(new BigDecimal("200.00"), destinationAccount.getBalance());

                // No transaction should be saved
                verify(transactionRepository, never())
                                .save(any(Transaction.class));
        }

        @Test
        void shouldRejectTransferToSameAccount() {

                assertThrows(IllegalArgumentException.class, () -> transactionService.transfer(
                                "1111111111111111",
                                "1111111111111111",
                                new BigDecimal("50.00"),
                                "transfer-test-001"));

                verify(accountRepository, never())
                                .findByAccountNumberForUpdate(anyString());

                verify(transactionRepository, never())
                                .save(any(Transaction.class));
        }

        @Test
        void shouldRejectTransferBetweenDifferentCurrencies() {

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account sourceAccount = new Account(
                                "1111111111111111",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                Account destinationAccount = new Account(
                                "2222222222222222",
                                AccountType.CURRENT,
                                "USD",
                                customer);

                sourceAccount.setBalance(new BigDecimal("500.00"));
                destinationAccount.setBalance(new BigDecimal("200.00"));

                stubNewReservation(
                                "transfer-test-001",
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("100.00"));

                when(accountRepository.findByAccountNumberForUpdate(
                                "1111111111111111"))
                                .thenReturn(Optional.of(sourceAccount));

                when(accountRepository.findByAccountNumberForUpdate(
                                "2222222222222222"))
                                .thenReturn(Optional.of(destinationAccount));

                assertThrows(IllegalArgumentException.class, () -> transactionService.transfer(
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("100.00"),
                                "transfer-test-001"));

                assertEquals(new BigDecimal("500.00"), sourceAccount.getBalance());
                assertEquals(new BigDecimal("200.00"), destinationAccount.getBalance());

                verify(transactionRepository, never())
                                .save(any(Transaction.class));
        }

        @Test
        void shouldThrowExceptionWhenSourceAccountDoesNotExist() {

                when(accountRepository.findByAccountNumberForUpdate(
                                "1111111111111111"))
                                .thenReturn(Optional.empty());

                stubNewReservation(
                                "transfer-test-001",
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("100.00"));

                assertThrows(AccountNotFoundException.class, () -> transactionService.transfer(
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("100.00"),
                                "transfer-test-001"));

                verify(transactionRepository, never())
                                .save(any(Transaction.class));
        }

        @Test
        void shouldThrowExceptionWhenDestinationAccountDoesNotExist() {

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account sourceAccount = new Account(
                                "1111111111111111",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                sourceAccount.setBalance(new BigDecimal("500.00"));

                stubNewReservation(
                                "transfer-test-001",
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("100.00"));

                when(accountRepository.findByAccountNumberForUpdate(
                                "1111111111111111"))
                                .thenReturn(Optional.of(sourceAccount));

                when(accountRepository.findByAccountNumberForUpdate(
                                "2222222222222222"))
                                .thenReturn(Optional.empty());

                assertThrows(AccountNotFoundException.class, () -> transactionService.transfer(
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("100.00"),
                                "transfer-test-001"));

                assertEquals(new BigDecimal("500.00"), sourceAccount.getBalance());

                verify(transactionRepository, never())
                                .save(any(Transaction.class));
        }

        @Test
        void shouldRejectTransferWithInvalidMonetaryPrecision() {

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account sourceAccount = new Account(
                                "1111111111111111",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                Account destinationAccount = new Account(
                                "2222222222222222",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                sourceAccount.setBalance(new BigDecimal("500.00"));
                destinationAccount.setBalance(new BigDecimal("200.00"));

                stubNewReservation(
                                "transfer-test-001",
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("100.999"));
                when(accountRepository.findByAccountNumberForUpdate(
                                "1111111111111111"))
                                .thenReturn(Optional.of(sourceAccount));

                when(accountRepository.findByAccountNumberForUpdate(
                                "2222222222222222"))
                                .thenReturn(Optional.of(destinationAccount));

                assertThrows(IllegalArgumentException.class, () -> transactionService.transfer(
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("100.999"),
                                "transfer-test-001"));

                assertEquals(new BigDecimal("500.00"), sourceAccount.getBalance());
                assertEquals(new BigDecimal("200.00"), destinationAccount.getBalance());

                verify(transactionRepository, never())
                                .save(any(Transaction.class));
        }

        @Test
        void shouldRejectTransferWithNullAmount() {

                assertThrows(IllegalArgumentException.class, () -> transactionService.transfer(
                                "1111111111111111",
                                "2222222222222222",
                                null,
                                "transfer-test-001"));

                verify(accountRepository, never())
                                .findByAccountNumberForUpdate(anyString());

                verify(transactionRepository, never())
                                .save(any(Transaction.class));
        }

        @Test
        void shouldRejectSameIdempotencyKeyWithDifferentAmount() {

                String idempotencyKey = "transfer-test-001";

                IdempotencyRecord existingRecord = mock(IdempotencyRecord.class);

                when(existingRecord.getSourceAccountNumber())
                                .thenReturn("1111111111111111");

                when(existingRecord.getDestinationAccountNumber())
                                .thenReturn("2222222222222222");

                when(existingRecord.getAmount())
                                .thenReturn(new BigDecimal("100.00"));

                when(idempotencyRecordRepository.reserveIdempotencyKey(
                                idempotencyKey,
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("200.00"))).thenReturn(0);

                when(idempotencyRecordRepository.findByIdempotencyKeyForUpdate(idempotencyKey))
                                .thenReturn(Optional.of(existingRecord));

                assertThrows(IdempotencyConflictException.class, () -> transactionService.transfer(
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("200.00"),
                                idempotencyKey));

                verify(accountRepository, never())
                                .findByAccountNumberForUpdate(anyString());

                verify(transactionRepository, never())
                                .save(any(Transaction.class));
        }

        @Test
        void shouldProcessTransferWhenUsingANewIdempotencyKey() {

                String newIdempotencyKey = "transfer-test-new-key";

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account sourceAccount = new Account(
                                "1111111111111111",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                sourceAccount.setBalance(new BigDecimal("500.00"));

                Account destinationAccount = new Account(
                                "2222222222222222",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                destinationAccount.setBalance(new BigDecimal("200.00"));

                stubNewReservation(
                                "transfer-test-new-key",
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("100.00"));

                when(accountRepository.findByAccountNumberForUpdate("1111111111111111"))
                                .thenReturn(Optional.of(sourceAccount));

                when(accountRepository.findByAccountNumberForUpdate("2222222222222222"))
                                .thenReturn(Optional.of(destinationAccount));

                when(transactionRepository.save(any(Transaction.class)))
                                .thenAnswer(invocation -> {
                                        Transaction transaction = invocation.getArgument(0);
                                        return transaction;
                                });

                var transactions = transactionService.transfer(
                                "1111111111111111",
                                "2222222222222222",
                                new BigDecimal("100.00"),
                                newIdempotencyKey);

                assertEquals(2, transactions.size());

                assertEquals(new BigDecimal("400.00"), sourceAccount.getBalance());
                assertEquals(new BigDecimal("300.00"), destinationAccount.getBalance());

                verify(idempotencyRecordRepository).save(any(IdempotencyRecord.class));
        }

        private void stubNewReservation(
                        String idempotencyKey,
                        String sourceAccountNumber,
                        String destinationAccountNumber,
                        BigDecimal amount) {

                IdempotencyRecord reservation = mock(IdempotencyRecord.class);

                when(idempotencyRecordRepository.reserveIdempotencyKey(
                                idempotencyKey,
                                sourceAccountNumber,
                                destinationAccountNumber,
                                amount)).thenReturn(1);

                when(idempotencyRecordRepository.findByIdempotencyKeyForUpdate(
                                idempotencyKey)).thenReturn(Optional.of(reservation));
        }

        @Test
        void shouldRejectFraudulentTransfer() {

                // Arrange: create customer
                Customer customer = new Customer(
                                "Haider",
                                "Ali",
                                "fraud-test@example.com");

                // Arrange: create source account
                Account sourceAccount = new Account(
                                "ACC001",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                sourceAccount.setBalance(new BigDecimal("15000"));

                // Arrange: create destination account
                Account destinationAccount = new Account(
                                "ACC002",
                                AccountType.CURRENT,
                                "GBP",
                                customer);

                destinationAccount.setBalance(new BigDecimal("2000"));

                BigDecimal amount = new BigDecimal("10000");
                String idempotencyKey = "fraud-test-001";

                // Arrange: mock idempotency reservation
                IdempotencyRecord idempotencyRecord = mock(IdempotencyRecord.class);

                when(idempotencyRecordRepository.reserveIdempotencyKey(
                                idempotencyKey,
                                "ACC001",
                                "ACC002",
                                amount)).thenReturn(1);

                when(idempotencyRecordRepository
                                .findByIdempotencyKeyForUpdate(idempotencyKey))
                                .thenReturn(Optional.of(idempotencyRecord));

                // Arrange: mock account locking
                when(accountRepository.findByAccountNumberForUpdate("ACC001"))
                                .thenReturn(Optional.of(sourceAccount));

                when(accountRepository.findByAccountNumberForUpdate("ACC002"))
                                .thenReturn(Optional.of(destinationAccount));

                // Arrange: simulate fraud detection
                when(fraudDetectionEngine.evaluate(any(FraudContext.class)))
                                .thenReturn(
                                                new FraudDetectionResult(
                                                                List.of(FraudReason.LARGE_TRANSACTION)));

                // Act: attempt fraudulent transfer
                FraudDetectedException exception = assertThrows(
                                FraudDetectedException.class,
                                () -> transactionService.transfer(
                                                "ACC001",
                                                "ACC002",
                                                amount,
                                                idempotencyKey));

                // Assert: correct fraud reason
                assertEquals(
                                List.of(FraudReason.LARGE_TRANSACTION),
                                exception.getReasons());

                // Assert: source balance unchanged
                assertEquals(
                                0,
                                new BigDecimal("15000")
                                                .compareTo(sourceAccount.getBalance()));

                // Assert: destination balance unchanged
                assertEquals(
                                0,
                                new BigDecimal("2000")
                                                .compareTo(destinationAccount.getBalance()));

                // Assert: no transaction records saved
                verify(transactionRepository, never())
                                .save(any(Transaction.class));

                // Assert: idempotency reservation not completed
                verify(idempotencyRecordRepository, never())
                                .save(any(IdempotencyRecord.class));

                // Assert: fraud engine received correct context
                verify(fraudDetectionEngine).evaluate(
                                new FraudContext(
                                                "ACC001",
                                                "ACC002",
                                                "GBP",
                                                amount));
        }

        @Test
        void shouldCreateOutboxEventForSuccessfulDeposit() {

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account account = new Account(
                                "ACC001", AccountType.CURRENT, "GBP", customer);

                when(accountRepository.findByAccountNumberForUpdate("ACC001"))
                                .thenReturn(Optional.of(account));

                Transaction transaction = transactionService.deposit(
                                "ACC001",
                                new BigDecimal("500.00"));

                verify(outboxService, times(1))
                                .createTransactionEvent(transaction);

                assertEquals(
                                0,
                                new BigDecimal("500.00").compareTo(account.getBalance()));
        }

        @Test
        void shouldNotCreateOutboxEventForInsufficientBalance() {

                Customer customer = new Customer(
                                "Haider", "Ali", "haider@example.com");

                Account account = new Account(
                                "ACC001", AccountType.CURRENT, "GBP", customer);

                when(accountRepository.findByAccountNumberForUpdate("ACC001"))
                                .thenReturn(Optional.of(account));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> transactionService.withdraw(
                                                "ACC001",
                                                new BigDecimal("500.00")));

                verify(outboxService, never())
                                .createTransactionEvent(any(Transaction.class));

                verify(transactionRepository, never())
                                .save(any(Transaction.class));

                assertEquals(
                                0,
                                BigDecimal.ZERO.compareTo(account.getBalance()));
        }
}
