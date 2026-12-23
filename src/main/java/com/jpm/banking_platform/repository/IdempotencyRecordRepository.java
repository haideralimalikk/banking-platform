
package com.jpm.banking_platform.repository;

import java.util.Optional;
import java.math.BigDecimal;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;

import com.jpm.banking_platform.entity.IdempotencyRecord;

public interface IdempotencyRecordRepository
        extends JpaRepository<IdempotencyRecord, Long> {

    Optional<IdempotencyRecord> findByIdempotencyKey(String idempotencyKey);

    @Query(value = """
            SELECT * FROM idempotency_records
            WHERE idempotency_key = :key
            FOR UPDATE
            """, nativeQuery = true)
    Optional<IdempotencyRecord> findByIdempotencyKeyForUpdate(
            @Param("key") String key
    );

    @Modifying
    @Query(value = """
            INSERT IGNORE INTO idempotency_records
            (idempotency_key, source_account_number, destination_account_number,
            amount, source_transaction_id, destination_transaction_id)
            VALUES (:key, :source, :destination, :amount, NULL, NULL)
            """, nativeQuery = true)
    int reserveIdempotencyKey(
            @Param("key") String key,
            @Param("source") String source,
            @Param("destination") String destination,
            @Param("amount") BigDecimal amount
    );
}
