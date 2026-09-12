package com.sentinal.monitoring.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinal.monitoring.dto.ServiceFailureEvent;
import com.sentinal.monitoring.model.DispatchOutbox;
import com.sentinal.monitoring.repository.DispatchOutboxRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class OutboxServiceTest {

    @Autowired
    private OutboxService outboxService;

    @Autowired
    private DispatchOutboxRepository repository;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void enqueueIsIdempotentByEventKey() {
        ServiceFailureEvent event = new ServiceFailureEvent(
                "service-health:9:nginx:outbox",
                9L,
                "i-abc",
                3L,
                "nginx",
                3,
                LocalDateTime.of(2026, 9, 12, 10, 0)
        );

        DispatchOutbox first = outboxService.enqueue(event, 11L, "cpu=80.0");
        DispatchOutbox second = outboxService.enqueue(event, 11L, "cpu=80.0");

        assertThat(second.getId()).isEqualTo(first.getId());
        assertThat(first.getStatus()).isEqualTo("PENDING");
        assertThat(repository.findByEventKey(event.eventKey())).isPresent();
        assertThat(first.getPayload()).contains("service-health:9:nginx:outbox");
        assertThat(objectMapper).isNotNull();
    }
}
