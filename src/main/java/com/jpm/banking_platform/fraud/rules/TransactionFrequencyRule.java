package com.jpm.banking_platform.fraud.rules;

import com.jpm.banking_platform.config.FraudProperties;
import com.jpm.banking_platform.entity.TransactionType;
import com.jpm.banking_platform.fraud.FraudRule;
import com.jpm.banking_platform.repository.TransactionRepository;
import java.time.LocalDateTime;
import org.springframework.stereotype.Component;
import com.jpm.banking_platform.fraud.FraudContext;
import com.jpm.banking_platform.fraud.FraudReason;

import java.time.Clock;

@Component
public class TransactionFrequencyRule implements FraudRule {
    private final TransactionRepository transactionRepository;
    private final FraudProperties fraudProperties;
    private final Clock clock;

        public TransactionFrequencyRule(
                TransactionRepository transactionRepository,
                FraudProperties fraudProperties,
                Clock clock) {

            this.transactionRepository = transactionRepository;
            this.fraudProperties = fraudProperties;
            this.clock = clock;
        }

        @Override
        public boolean isFraudulent(FraudContext context) {
            long transactionCount = transactionRepository.countByAccount_AccountNumberAndTypeAndTimestampGreaterThanEqual(
                    context.sourceAccountNumber(),
                    TransactionType.WITHDRAWAL,
                    LocalDateTime.now(clock).minusMinutes(1)
            );
            return transactionCount + 1 >= fraudProperties.getMaxTransactionsPerMinute();        
        }

        @Override
        public FraudReason getReason() {
            return FraudReason.HIGH_TRANSACTION_FREQUENCY;
        }
}
