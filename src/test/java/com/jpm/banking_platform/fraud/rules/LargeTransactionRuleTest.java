package com.jpm.banking_platform.fraud.rules;

import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.jpm.banking_platform.config.FraudProperties;
import com.jpm.banking_platform.fraud.FraudContext;

class LargeTransactionRuleTest {
    
    private LargeTransactionRule rule;

    @BeforeEach
    void setUp() {
        FraudProperties properties = new FraudProperties();

        properties.setLargeTransactionThreshold(
            new BigDecimal("10000")
        );

        rule = new LargeTransactionRule(properties);
    }

    @Test
    void shouldNotFlagAmountBelowThreshold(){
        FraudContext context = new FraudContext(
            "ACC001",
            "ACC002",
            "GBP",
            new BigDecimal("5000.00")
        );
        assertFalse(rule.isFraudulent(context));
    }

    @Test
    void shouldFlagAmountEqualToThreshold(){
        FraudContext context = new FraudContext(
            "ACC001",
            "ACC002",
            "GBP",
            new BigDecimal("10000.00")
        );
        assertTrue(rule.isFraudulent(context));
    }

    @Test
    void shouldFlagAmountAboveThreshold(){
        FraudContext context = new FraudContext(
            "ACC001",
            "ACC002",
            "GBP",
            new BigDecimal("10000.01")
        );
        assertTrue(rule.isFraudulent(context));
    }

    @Test
    void shouldNotFlagAmountJustBelowThreshold(){
        FraudContext context = new FraudContext(
            "ACC001",
            "ACC002",
            "GBP",
            new BigDecimal("9999.99")
        );
        assertFalse(rule.isFraudulent(context));
    }

   @Test
    void shouldRespectConfiguredThreshold() {

        FraudProperties properties = new FraudProperties();

        properties.setLargeTransactionThreshold(
            new BigDecimal("5000")
        );

        LargeTransactionRule customRule =
            new LargeTransactionRule(properties);

        FraudContext context = new FraudContext(
            "ACC001",
            "ACC002",
            "GBP",
            new BigDecimal("6000")
        );

        assertTrue(customRule.isFraudulent(context));
    }
}
