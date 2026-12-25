CREATE TABLE customers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    email VARCHAR(255) NOT NULL,
    first_name VARCHAR(255) NOT NULL,
    last_name VARCHAR(255) NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_customers_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_general_ci;


CREATE TABLE accounts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    account_number VARCHAR(20) NOT NULL,
    account_type ENUM('CURRENT', 'SAVINGS') NOT NULL,
    balance DECIMAL(19,4) NOT NULL,
    currency_code VARCHAR(3) NOT NULL,
    customer_id BIGINT NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_accounts_account_number (account_number),
    KEY fk_accounts_customer (customer_id),

    CONSTRAINT fk_accounts_customer
        FOREIGN KEY (customer_id) REFERENCES customers(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_general_ci;


CREATE TABLE transactions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    amount DECIMAL(19,4) NOT NULL,
    currency_code VARCHAR(3) NOT NULL,
    description VARCHAR(255) DEFAULT NULL,
    reference VARCHAR(255) NOT NULL,
    timestamp DATETIME(6) NOT NULL,
    type ENUM('DEPOSIT', 'TRANSFER', 'WITHDRAWAL') NOT NULL,
    account_id BIGINT NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_transactions_reference (reference),

    KEY idx_transactions_fraud_covering
        (account_id, type, timestamp, amount),

    CONSTRAINT fk_transactions_account
        FOREIGN KEY (account_id) REFERENCES accounts(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_general_ci;


CREATE TABLE idempotency_records (
    id BIGINT NOT NULL AUTO_INCREMENT,
    amount DECIMAL(19,4) NOT NULL,
    destination_account_number VARCHAR(255) NOT NULL,
    destination_transaction_id BIGINT DEFAULT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    source_account_number VARCHAR(255) NOT NULL,
    source_transaction_id BIGINT DEFAULT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_idempotency_key (idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_general_ci;