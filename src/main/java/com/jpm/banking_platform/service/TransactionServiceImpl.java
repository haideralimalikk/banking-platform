
package com.jpm.banking_platform.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Isolation;
import com.jpm.banking_platform.fraud.FraudDetectionEngine;
import com.jpm.banking_platform.fraud.FraudDetectionResult;
import com.jpm.banking_platform.fraud.FraudContext;
import com.jpm.banking_platform.exception.FraudDetectedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.entity.IdempotencyRecord;
import com.jpm.banking_platform.entity.Transaction;
import com.jpm.banking_platform.entity.TransactionType;
import com.jpm.banking_platform.exception.AccountNotFoundException;
import com.jpm.banking_platform.exception.IdempotencyConflictException;
import com.jpm.banking_platform.repository.AccountRepository;
import com.jpm.banking_platform.repository.IdempotencyRecordRepository;
import com.jpm.banking_platform.repository.TransactionRepository;
import com.jpm.banking_platform.validation.CurrencyValidator;
import com.jpm.banking_platform.validation.MoneyValidator;

@Service
public class TransactionServiceImpl implements TransactionService {

        private final AccountRepository accountRepository;
        private final TransactionRepository transactionRepository;
        private final IdempotencyRecordRepository idempotencyRecordRepository;
        private final FraudDetectionEngine fraudDetectionEngine;
        private final OutboxService outboxService;

        public TransactionServiceImpl(
                        AccountRepository accountRepository,
                        TransactionRepository transactionRepository,
                        IdempotencyRecordRepository idempotencyRecordRepository,
                        FraudDetectionEngine fraudDetectionEngine,
                        OutboxService outboxService) {

                this.accountRepository = accountRepository;
                this.transactionRepository = transactionRepository;
                this.idempotencyRecordRepository = idempotencyRecordRepository;
                this.fraudDetectionEngine = fraudDetectionEngine;
                this.outboxService = outboxService;
        }

        @Override
        @Transactional
        public Transaction deposit(String accountNumber, BigDecimal amount) {

                validateAmount(amount);

                Account account = accountRepository.findByAccountNumberForUpdate(accountNumber)
                                .orElseThrow(() -> new AccountNotFoundException(accountNumber));

                validateCurrencyPrecision(amount, account);

                account.setBalance(account.getBalance().add(amount));

                Transaction transaction = createTransaction(
                                account,
                                TransactionType.DEPOSIT,
                                amount,
                                "Money deposited");

                Transaction savedTransaction = transactionRepository.save(transaction);

                outboxService.createTransactionEvent(savedTransaction);

                return savedTransaction;

        }

        @Override
        @Transactional(isolation = Isolation.READ_COMMITTED)
        public List<Transaction> transfer(
                        String sourceAccountNumber,
                        String destinationAccountNumber,
                        BigDecimal amount,
                        String idempotencyKey) {

                // 1. Validate the idempotency key
                if (idempotencyKey == null || idempotencyKey.isBlank()) {
                        throw new IllegalArgumentException("Idempotency key is required");
                }

                // 2. Validate the amount before reserving the key
                validateAmount(amount);

                // 3. Prevent transferring to the same account
                if (sourceAccountNumber.equals(destinationAccountNumber)) {
                        throw new IllegalArgumentException(
                                        "Source and destination accounts cannot be the same");
                }

                // 4. Atomically reserve the idempotency key
                int reservation = idempotencyRecordRepository.reserveIdempotencyKey(
                                idempotencyKey,
                                sourceAccountNumber,
                                destinationAccountNumber,
                                amount);

                // 5. If the key already exists, handle the duplicate request
                if (reservation == 0) {

                        IdempotencyRecord record = idempotencyRecordRepository
                                        .findByIdempotencyKeyForUpdate(idempotencyKey)
                                        .orElseThrow(() -> new IllegalStateException(
                                                        "Idempotency record could not be found"));

                        boolean sameRequest = record.getSourceAccountNumber().equals(sourceAccountNumber)
                                        && record.getDestinationAccountNumber().equals(destinationAccountNumber)
                                        && record.getAmount().compareTo(amount) == 0;

                        if (!sameRequest) {
                                throw new IdempotencyConflictException(
                                                "Idempotency key has already been used for a different transfer");
                        }

                        Transaction originalWithdrawal = transactionRepository
                                        .findById(record.getSourceTransactionId())
                                        .orElseThrow(() -> new IllegalStateException(
                                                        "Original transfer transaction not found"));

                        Transaction originalDeposit = transactionRepository
                                        .findById(record.getDestinationTransactionId())
                                        .orElseThrow(() -> new IllegalStateException(
                                                        "Original transfer transaction not found"));

                        return List.of(originalWithdrawal, originalDeposit);
                }

                // 6. Load the reservation created by this request
                IdempotencyRecord idempotencyRecord = idempotencyRecordRepository
                                .findByIdempotencyKeyForUpdate(idempotencyKey)
                                .orElseThrow(() -> new IllegalStateException(
                                                "Idempotency reservation could not be found"));

                // 7. Lock both accounts in a consistent order
                String firstAccountNumber = sourceAccountNumber.compareTo(destinationAccountNumber) < 0
                                ? sourceAccountNumber
                                : destinationAccountNumber;

                String secondAccountNumber = sourceAccountNumber.compareTo(destinationAccountNumber) < 0
                                ? destinationAccountNumber
                                : sourceAccountNumber;

                Account firstAccount = accountRepository
                                .findByAccountNumberForUpdate(firstAccountNumber)
                                .orElseThrow(() -> new AccountNotFoundException(
                                                "Account not found: " + firstAccountNumber));

                Account secondAccount = accountRepository
                                .findByAccountNumberForUpdate(secondAccountNumber)
                                .orElseThrow(() -> new AccountNotFoundException(
                                                "Account not found: " + secondAccountNumber));

                // 8. Identify source and destination
                Account sourceAccount = sourceAccountNumber.equals(firstAccountNumber)
                                ? firstAccount
                                : secondAccount;

                Account destinationAccount = destinationAccountNumber.equals(firstAccountNumber)
                                ? firstAccount
                                : secondAccount;

                // 9. Validate currencies
                if (!sourceAccount.getCurrencyCode()
                                .equals(destinationAccount.getCurrencyCode())) {
                        throw new IllegalArgumentException(
                                        "Source and destination accounts must have the same currency");
                }

                // 10. Validate monetary precision
                validateCurrencyPrecision(amount, sourceAccount);
                validateCurrencyPrecision(amount, destinationAccount);

                // 11. Check sufficient balance
                if (sourceAccount.getBalance().compareTo(amount) < 0) {
                        throw new IllegalArgumentException("Insufficient account balance");
                }

                // 12. Evaluate fraud detection rules
                if ("GBP".equals(sourceAccount.getCurrencyCode())) {

                        FraudContext fraudContext = new FraudContext(
                                        sourceAccountNumber,
                                        destinationAccountNumber,
                                        sourceAccount.getCurrencyCode(),
                                        amount);

                        FraudDetectionResult fraudResult = fraudDetectionEngine.evaluate(fraudContext);

                        if (fraudResult.isFraudulent()) {
                                throw new FraudDetectedException(fraudResult.reasons());
                        }
                }

                // 12. Update balances
                sourceAccount.setBalance(sourceAccount.getBalance().subtract(amount));
                destinationAccount.setBalance(destinationAccount.getBalance().add(amount));

                // 13. Create transaction records
                Transaction withdrawal = createTransaction(
                                sourceAccount,
                                TransactionType.WITHDRAWAL,
                                amount,
                                "Money transferred to " + destinationAccountNumber);

                Transaction deposit = createTransaction(
                                destinationAccount,
                                TransactionType.DEPOSIT,
                                amount,
                                "Money received from " + sourceAccountNumber);

                // 14. Save both transactions
                Transaction savedWithdrawal = transactionRepository.save(withdrawal);
                Transaction savedDeposit = transactionRepository.save(deposit);

                outboxService.createTransactionEvent(savedWithdrawal);
                outboxService.createTransactionEvent(savedDeposit);
                // 15. Complete the existing idempotency reservation
                idempotencyRecord.setSourceTransactionId(savedWithdrawal.getId());
                idempotencyRecord.setDestinationTransactionId(savedDeposit.getId());

                idempotencyRecordRepository.save(idempotencyRecord);

                return List.of(savedWithdrawal, savedDeposit);
        }

        @Override
        @Transactional
        public Transaction withdraw(String accountNumber, BigDecimal amount) {

                validateAmount(amount);

                Account account = accountRepository.findByAccountNumberForUpdate(accountNumber)
                                .orElseThrow(() -> new AccountNotFoundException(accountNumber));

                validateCurrencyPrecision(amount, account);

                if (account.getBalance().compareTo(amount) < 0) {
                        throw new IllegalArgumentException("Insufficient account balance");
                }

                account.setBalance(account.getBalance().subtract(amount));

                Transaction transaction = createTransaction(
                                account,
                                TransactionType.WITHDRAWAL,
                                amount,
                                "Money withdrawn");

                Transaction savedTransaction = transactionRepository.save(transaction);

                outboxService.createTransactionEvent(savedTransaction);

                return savedTransaction;
        }

        private void validateAmount(BigDecimal amount) {

                if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                        throw new IllegalArgumentException(
                                        "Transaction amount must be greater than zero");
                }
        }

        private void validateCurrencyPrecision(BigDecimal amount, Account account) {

                if (!CurrencyValidator.isSupported(account.getCurrencyCode())
                                || !MoneyValidator.hasValidPrecision(amount, account.getCurrencyCode())) {

                        throw new IllegalArgumentException(
                                        "Invalid monetary precision for currency: "
                                                        + account.getCurrencyCode());
                }
        }

        private Transaction createTransaction(
                        Account account,
                        TransactionType type,
                        BigDecimal amount,
                        String description) {

                String reference = UUID.randomUUID().toString();

                return new Transaction(
                                reference,
                                account,
                                type,
                                amount,
                                account.getCurrencyCode(),
                                description);
        }

        @Override
        @Transactional(readOnly = true)
        public List<Transaction> getTransactionsByAccountNumber(String accountNumber) {

                Account account = accountRepository.findByAccountNumber(accountNumber)
                                .orElseThrow(() -> new AccountNotFoundException(accountNumber));

                return transactionRepository.findByAccountId(account.getId());
        }

        @Override
        @Transactional(readOnly = true)
        public Page<Transaction> getTransactionsByAccountNumber(
                        String accountNumber,
                        Pageable pageable) {

                Account account = accountRepository
                                .findByAccountNumber(accountNumber)
                                .orElseThrow(() -> new AccountNotFoundException(accountNumber));

                return transactionRepository.findByAccountId(
                                account.getId(),
                                pageable);
        }
}
