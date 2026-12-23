package com.jpm.banking_platform.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.jpm.banking_platform.entity.Transaction;
import com.jpm.banking_platform.entity.TransactionType;

public class TransactionResponse {

    private Long id;
    private String reference;
    private TransactionType type;
    private BigDecimal amount;
    private String currencyCode;
    private LocalDateTime timestamp;
    private String description;

    public TransactionResponse(Transaction transaction) {
        this.id = transaction.getId();
        this.reference = transaction.getReference();
        this.type = transaction.getType();
        this.amount = transaction.getAmount();
        this.currencyCode = transaction.getCurrencyCode();
        this.timestamp = transaction.getTimestamp();
        this.description = transaction.getDescription();
    }

    public Long getId() {
        return id;
    }

    public String getReference() {
        return reference;
    }

    public TransactionType getType() {
        return type;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public String getDescription() {
        return description;
    }
}