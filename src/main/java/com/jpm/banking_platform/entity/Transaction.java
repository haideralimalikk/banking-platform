package com.jpm.banking_platform.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import jakarta.persistence.Index;
import jakarta.persistence.*;

@Entity
@Table(
    name = "transactions",
    indexes = {
        @Index(
            name = "idx_transactions_fraud_covering",
            columnList = "account_id, type, timestamp, amount"
        )
    }
)
public class Transaction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String reference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currencyCode;

    @Column(nullable = false)
    private LocalDateTime timestamp;

    private String description;

    public Transaction() {
    }

    public Transaction(String reference, Account account,
                       TransactionType type, BigDecimal amount,
                       String currencyCode, String description) {

        this.reference = reference;
        this.account = account;
        this.type = type;
        this.amount = amount;
        this.currencyCode = currencyCode;
        this.description = description;
        this.timestamp = LocalDateTime.now();
    }

    // Getters

    public Long getId() {
        return id;
    }

    public String getReference() {
        return reference;
    }

    public Account getAccount() {
        return account;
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