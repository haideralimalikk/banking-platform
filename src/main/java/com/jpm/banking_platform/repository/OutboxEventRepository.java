package com.jpm.banking_platform.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.jpm.banking_platform.entity.OutboxEvent;
import com.jpm.banking_platform.entity.OutboxStatus;

@Repository
public interface OutboxEventRepository
        extends JpaRepository<OutboxEvent, Long> {

    List<OutboxEvent> findTop100ByStatusOrderByCreatedAtAscIdAsc(
            OutboxStatus status
    );

    long countByStatus(OutboxStatus status);
}