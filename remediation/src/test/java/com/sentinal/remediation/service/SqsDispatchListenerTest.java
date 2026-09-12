package com.sentinal.remediation.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinal.remediation.dto.CreateRemediationTaskRequest;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.model.RemediationEventType;
import com.sentinal.remediation.model.RemediationRisk;
import com.sentinal.remediation.model.RemediationStatus;
import com.sentinal.remediation.model.RunbookKey;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.Message;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SqsDispatchListenerTest {

    @Test
    void createsTaskMarksIncidentAndDeletesMessage() throws Exception {
        SqsClient sqsClient = mock(SqsClient.class);
        RemediationOrchestrationService orchestrationService = mock(RemediationOrchestrationService.class);
        RemediationTaskService taskService = mock(RemediationTaskService.class);
        IncidentClient incidentClient = mock(IncidentClient.class);
        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        SqsDispatchListener listener = new SqsDispatchListener(
                sqsClient,
                orchestrationService,
                taskService,
                incidentClient,
                mapper,
                "http://local/queue"
        );

        CreateRemediationTaskRequest request = new CreateRemediationTaskRequest(
                "event-1",
                1L,
                11L,
                "nginx",
                RemediationEventType.SERVICE_UNHEALTHY,
                "nginx failed",
                LocalDateTime.of(2026, 9, 12, 10, 0),
                "cpu=80.0"
        );
        when(orchestrationService.createAndPlan(any())).thenReturn(task(11L, 42L));

        listener.handle(Message.builder()
                .body(mapper.writeValueAsString(request))
                .receiptHandle("abc")
                .build());

        verify(incidentClient).markRemediating(11L, 42L);
        verify(sqsClient).deleteMessage(any(DeleteMessageRequest.class));
    }

    private RemediationTaskResponse task(Long incidentId, Long taskId) {
        LocalDateTime now = LocalDateTime.now();
        return new RemediationTaskResponse(
                taskId,
                "event-1",
                1L,
                incidentId,
                7L,
                "nginx",
                RemediationEventType.SERVICE_UNHEALTHY,
                RunbookKey.RESTART_SYSTEMD_SERVICE,
                RemediationRisk.MEDIUM,
                RemediationStatus.WAITING_APPROVAL,
                "nginx failed",
                "1",
                true,
                "plan",
                null,
                null,
                now,
                "cpu=80.0",
                0,
                now,
                now,
                null,
                null,
                null,
                false,
                null,
                null,
                List.of()
        );
    }
}
