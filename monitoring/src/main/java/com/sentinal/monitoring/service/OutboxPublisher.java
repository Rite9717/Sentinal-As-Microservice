package com.sentinal.monitoring.service;

import com.sentinal.monitoring.model.DispatchOutbox;
import com.sentinal.monitoring.repository.DispatchOutboxRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

import java.time.LocalDateTime;
import java.util.List;

@Component
@Slf4j
@ConditionalOnProperty(prefix = "sentinal.dispatch", name = "publisher-enabled", havingValue = "true", matchIfMissing = false)
public class OutboxPublisher {

    private final DispatchOutboxRepository repository;
    private final SqsClient sqsClient;
    private final int maxAttempts;

    public OutboxPublisher(
            DispatchOutboxRepository repository,
            SqsClient sqsClient,
            @Value("${sentinal.dispatch.max-attempts:5}") int maxAttempts
    ) {
        this.repository = repository;
        this.sqsClient = sqsClient;
        this.maxAttempts = Math.max(1, maxAttempts);
    }

    @Scheduled(fixedDelayString = "${sentinal.dispatch.publisher-delay-ms:5000}")
    public void publishDue() {
        List<DispatchOutbox> due = repository.findTop20ByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
                "PENDING",
                LocalDateTime.now()
        );
        due.forEach(this::publish);
    }

    @Transactional
    public void publish(DispatchOutbox row) {
        try {
            sqsClient.sendMessage(SendMessageRequest.builder()
                    .queueUrl(row.getDestination())
                    .messageBody(row.getPayload())
                    .build());
            row.setStatus("PUBLISHED");
            row.setPublishedAt(LocalDateTime.now());
            row.setLastError(null);
            repository.save(row);
        } catch (Exception exception) {
            int attempts = row.getAttemptCount() + 1;
            row.setAttemptCount(attempts);
            row.setLastError(exception.getMessage());
            if (attempts >= maxAttempts) {
                row.setStatus("DEAD");
                log.error("Dispatch outbox {} moved to DLQ after {} attempts: {}", row.getEventKey(), attempts, exception.getMessage());
            } else {
                row.setNextAttemptAt(LocalDateTime.now().plusSeconds((long) Math.pow(2, attempts)));
                log.warn("Dispatch outbox {} publish failed (attempt {}): {}", row.getEventKey(), attempts, exception.getMessage());
            }
            repository.save(row);
        }
    }
}
