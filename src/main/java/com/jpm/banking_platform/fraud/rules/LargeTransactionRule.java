package com.jpm.banking_platform.fraud.rules;
import com.jpm.banking_platform.fraud.FraudContext;
import com.jpm.banking_platform.fraud.FraudReason;
import com.jpm.banking_platform.fraud.FraudRule;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import com.jpm.banking_platform.config.FraudProperties;

@Component
public class LargeTransactionRule implements FraudRule {
    

    private final FraudProperties fraudProperties;

    public LargeTransactionRule(FraudProperties fraudProperties) {
        this.fraudProperties = fraudProperties;
    }

    @Override
    public boolean isFraudulent(FraudContext context){
        // Check if the transaction amount exceeds a certain threshold
        return context.amount().compareTo(fraudProperties.getLargeTransactionThreshold()) >= 0;
    }

    @Override
    public FraudReason getReason() {
        return FraudReason.LARGE_TRANSACTION;
    }
}
