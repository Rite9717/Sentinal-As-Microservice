package com.sentinal.monitoring.service;

import com.sentinal.monitoring.model.DispatchOutbox;
import com.sentinal.monitoring.repository.DispatchOutboxRepository;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageResponse;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OutboxPublisherTest {

    @Test
    void marksDeadAfterExhaustedAttempts() {
        DispatchOutboxRepository repository = mock(DispatchOutboxRepository.class);
        SqsClient sqsClient = mock(SqsClient.class);
        when(sqsClient.sendMessage(any(SendMessageRequest.class))).thenThrow(new RuntimeException("queue down"));
        when(repository.save(any(DispatchOutbox.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OutboxPublisher publisher = new OutboxPublisher(repository, sqsClient, 1);
        DispatchOutbox row = new DispatchOutbox();
        row.setEventKey("event-dead");
        row.setPayload("{}");
        row.setDestination("http://local/queue");
        row.setStatus("PENDING");
        row.setAttemptCount(0);
        row.setCreatedAt(LocalDateTime.now());
        row.setNextAttemptAt(LocalDateTime.now());

        publisher.publish(row);

        assertThat(row.getStatus()).isEqualTo("DEAD");
        assertThat(row.getAttemptCount()).isEqualTo(1);
    }

    @Test
    void marksPublishedOnSuccess() {
        DispatchOutboxRepository repository = mock(DispatchOutboxRepository.class);
        SqsClient sqsClient = mock(SqsClient.class);
        when(sqsClient.sendMessage(any(SendMessageRequest.class))).thenReturn(SendMessageResponse.builder().build());
        when(repository.save(any(DispatchOutbox.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OutboxPublisher publisher = new OutboxPublisher(repository, sqsClient, 5);
        DispatchOutbox row = new DispatchOutbox();
        row.setEventKey("event-ok");
        row.setPayload("{}");
        row.setDestination("http://local/queue");
        row.setStatus("PENDING");
        row.setCreatedAt(LocalDateTime.now());
        row.setNextAttemptAt(LocalDateTime.now());

        publisher.publish(row);

        assertThat(row.getStatus()).isEqualTo("PUBLISHED");
        assertThat(row.getPublishedAt()).isNotNull();
    }
}
