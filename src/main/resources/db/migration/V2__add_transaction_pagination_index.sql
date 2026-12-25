CREATE INDEX idx_transactions_pagination
ON transactions (account_id, timestamp, id);