CREATE TABLE outbox_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_id VARCHAR(36) NOT NULL,
    aggregate_id VARCHAR(20) NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    payload LONGTEXT NOT NULL,
    status ENUM('PENDING', 'PUBLISHED') NOT NULL,
    created_at DATETIME(6) NOT NULL,
    published_at DATETIME(6) DEFAULT NULL,
    retry_count INT NOT NULL DEFAULT 0,

    PRIMARY KEY (id),

    CONSTRAINT uk_outbox_event_id
        UNIQUE (event_id),

    INDEX idx_outbox_status_created
        (status, created_at, id)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_general_ci;