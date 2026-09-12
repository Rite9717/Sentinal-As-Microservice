package com.sentinal.monitoring.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinal.monitoring.dto.CreateRemediationTaskRequest;
import com.sentinal.monitoring.dto.ServiceFailureEvent;
import com.sentinal.monitoring.model.DispatchOutbox;
import com.sentinal.monitoring.repository.DispatchOutboxRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
public class OutboxService {

    private final DispatchOutboxRepository repository;
    private final ObjectMapper objectMapper;
    private final String destination;

    public OutboxService(
            DispatchOutboxRepository repository,
            ObjectMapper objectMapper,
            @Value("${sentinal.dispatch.queue-url:local-http}") String destination
    ) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.destination = destination == null || destination.isBlank() ? "local-http" : destination;
    }

    @Transactional
    public DispatchOutbox enqueue(ServiceFailureEvent event, Long incidentId, String beforeEvidence) {
        return repository.findByEventKey(event.eventKey()).orElseGet(() -> insert(event, incidentId, beforeEvidence));
    }

    private DispatchOutbox insert(ServiceFailureEvent event, Long incidentId, String beforeEvidence) {
        CreateRemediationTaskRequest request = new CreateRemediationTaskRequest(
                event.eventKey(),
                event.instanceDbId(),
                incidentId,
                event.serviceName(),
                "SERVICE_UNHEALTHY",
                event.serviceName() + " failed " + event.consecutiveFailures()
                        + " consecutive Prometheus health checks",
                event.episodeStartedAt() == null
                        ? null
                        : DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(event.episodeStartedAt()),
                beforeEvidence
        );
        DispatchOutbox row = new DispatchOutbox();
        row.setEventKey(event.eventKey());
        row.setPayload(write(request));
        row.setDestination(destination);
        row.setStatus("PENDING");
        row.setAttemptCount(0);
        row.setCreatedAt(LocalDateTime.now());
        row.setNextAttemptAt(LocalDateTime.now());
        try {
            return repository.saveAndFlush(row);
        } catch (DataIntegrityViolationException exception) {
            return repository.findByEventKey(event.eventKey()).orElseThrow(() -> exception);
        }
    }

    private String write(CreateRemediationTaskRequest request) {
        try {
            return objectMapper.writeValueAsString(request);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize remediation dispatch payload", exception);
        }
    }
}
