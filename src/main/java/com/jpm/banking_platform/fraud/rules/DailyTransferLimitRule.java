package com.jpm.banking_platform.fraud.rules;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.stereotype.Component;

import com.jpm.banking_platform.config.FraudProperties;
import com.jpm.banking_platform.repository.TransactionRepository;
import com.jpm.banking_platform.fraud.FraudRule;
import com.jpm.banking_platform.fraud.FraudContext;
import com.jpm.banking_platform.fraud.FraudReason;
import com.jpm.banking_platform.entity.TransactionType;

@Component
public class DailyTransferLimitRule implements FraudRule {

    private final TransactionRepository transactionRepository;
    private final FraudProperties fraudProperties;
    private final Clock clock;

    public DailyTransferLimitRule(
            TransactionRepository transactionRepository,
            FraudProperties fraudProperties,
            Clock clock) {

        this.transactionRepository = transactionRepository;
        this.fraudProperties = fraudProperties;
        this.clock = clock;
    }

    @Override
    public boolean isFraudulent(FraudContext context) {

        LocalDate today = LocalDate.now(clock);

        LocalDateTime startOfToday = today.atStartOfDay();

        LocalDateTime startOfTomorrow =
                today.plusDays(1).atStartOfDay();

        BigDecimal totalAmountToday =
                transactionRepository.sumTransactionAmounts(
                    context.sourceAccountNumber(),
                    TransactionType.WITHDRAWAL,
                    startOfToday,
                    startOfTomorrow
                );

        BigDecimal projectedTotal =
                totalAmountToday.add(context.amount());

        return projectedTotal.compareTo(
                fraudProperties.getDailyTransferLimit()) > 0;
    }

    @Override
    public FraudReason getReason() {
        return FraudReason.DAILY_LIMIT_EXCEEDED;
    }
}