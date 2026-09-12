package com.sentinal.monitoring.service;

import com.sentinal.monitoring.dto.ServiceFailureEvent;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RemediationDispatchServiceTest {

    private final ServiceFailureEvent event = new ServiceFailureEvent(
            "service-health:1:nginx:abc",
            1L,
            "i-123",
            7L,
            "nginx",
            3,
            LocalDateTime.of(2026, 9, 12, 10, 0)
    );

    @Test
    void httpModeCallsRemediationDirectly() {
        RemediationClient client = mock(RemediationClient.class);
        OutboxService outbox = mock(OutboxService.class);
        when(client.createServiceRecoveryTask(event, 11L, "cpu=1")).thenReturn(new RemediationClient.DispatchResult(42L, false));

        RemediationClient.DispatchResult result = new RemediationDispatchService(client, outbox, "http")
                .dispatch(event, 11L, "cpu=1");

        assertThat(result.remediationTaskId()).isEqualTo(42L);
        verifyNoInteractions(outbox);
    }

    @Test
    void sqsModeWritesOutboxAndDoesNotCallHttp() {
        RemediationClient client = mock(RemediationClient.class);
        OutboxService outbox = mock(OutboxService.class);

        RemediationClient.DispatchResult result = new RemediationDispatchService(client, outbox, "sqs")
                .dispatch(event, 11L, "cpu=1");

        assertThat(result.remediationTaskId()).isNull();
        verify(outbox).enqueue(event, 11L, "cpu=1");
        verifyNoInteractions(client);
    }
}
