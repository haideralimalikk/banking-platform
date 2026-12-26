package com.jpm.banking_platform.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:mariadb://localhost:3306/banking_platform_test"
})
class TransactionEventProducerIntegrationTest {

    @Autowired
    private TransactionEventProducer producer;

    @Test
    void shouldPublishEventToKafka() throws Exception {

        TransactionEvent event = new TransactionEvent(
                UUID.randomUUID().toString(),
                UUID.randomUUID().toString(),
                "ACC001",
                "DEPOSIT",
                new BigDecimal("500"),
                "GBP",
                Instant.now()
        );

        var result = producer.publish(event)
                .get(10, TimeUnit.SECONDS);

        assertNotNull(result);

        assertEquals(
                "transaction-events",
                result.getRecordMetadata().topic()
        );

        assertEquals(
                "ACC001",
                result.getProducerRecord().key()
        );

        assertTrue(
                result.getRecordMetadata().offset() >= 0
        );

        System.out.println(
                "Partition: " + result.getRecordMetadata().partition()
        );

        System.out.println(
                "Offset: " + result.getRecordMetadata().offset()
        );
    }
}