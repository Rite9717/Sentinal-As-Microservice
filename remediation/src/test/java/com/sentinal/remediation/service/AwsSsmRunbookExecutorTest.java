package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.model.RemediationEventType;
import com.sentinal.remediation.model.RemediationRisk;
import com.sentinal.remediation.model.RemediationStatus;
import com.sentinal.remediation.model.RunbookKey;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.model.Command;
import software.amazon.awssdk.services.ssm.model.SendCommandRequest;
import software.amazon.awssdk.services.ssm.model.SendCommandResponse;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AwsSsmRunbookExecutorTest {

    @Test
    void sendsNarrowSystemdRestartThroughAwsRunShellScript() {
        AwsStsService stsService = mock(AwsStsService.class);
        SsmClientFactory clientFactory = mock(SsmClientFactory.class);
        SsmClient ssmClient = mock(SsmClient.class);
        AwsSessionCredentials credentials = AwsSessionCredentials.create("access", "secret", "token");
        when(stsService.assumeRole(
                "arn:aws:iam::123456789012:role/SentinalRemediationRole",
                "external-id",
                "sentinal-remediation-42"
        )).thenReturn(credentials);
        when(clientFactory.create("us-east-1", credentials)).thenReturn(ssmClient);
        when(ssmClient.sendCommand(org.mockito.ArgumentMatchers.any(SendCommandRequest.class)))
                .thenReturn(SendCommandResponse.builder()
                        .command(Command.builder().commandId("command-42").build())
                        .build());
        AwsSsmRunbookExecutor executor = new AwsSsmRunbookExecutor(stsService, clientFactory, 120);

        String commandId = executor.execute(task(), context());

        ArgumentCaptor<SendCommandRequest> requestCaptor = ArgumentCaptor.forClass(SendCommandRequest.class);
        verify(ssmClient).sendCommand(requestCaptor.capture());
        SendCommandRequest request = requestCaptor.getValue();
        assertThat(commandId).isEqualTo("command-42");
        assertThat(request.documentName()).isEqualTo("AWS-RunShellScript");
        assertThat(request.instanceIds()).containsExactly("i-1234567890abcdef0");
        assertThat(request.parameters().get("commands"))
                .containsExactly("systemctl restart nginx.service");
        assertThat(request.timeoutSeconds()).isEqualTo(120);
        verify(ssmClient).close();
    }

    private RemediationTaskResponse task() {
        LocalDateTime now = LocalDateTime.now();
        return new RemediationTaskResponse(
                42L,
                "event-42",
                1L,
                null,
                99L,
                "nginx",
                RemediationEventType.SERVICE_UNHEALTHY,
                RunbookKey.RESTART_SYSTEMD_SERVICE,
                RemediationRisk.MEDIUM,
                RemediationStatus.EXECUTING,
                "nginx failed health checks",
                "1",
                true,
                "Approved deterministic service restart runbook",
                null,
                null,
                now,
                "cpu=81.0 memory=72.0",
                0,
                now,
                now,
                now,
                now,
                null,
                false,
                null,
                null,
                List.of()
        );
    }

    private InstanceRemediationContextDto context() {
        return new InstanceRemediationContextDto(
                1L,
                "i-1234567890abcdef0",
                99L,
                "123456789012",
                "us-east-1",
                "arn:aws:iam::123456789012:role/SentinalRemediationRole",
                "external-id",
                "UP",
                "READY_FOR_MONITORING",
                "http://prometheus:9090",
                "CONNECTED",
                null,
                true,
                "MANUAL_APPROVAL",
                List.of("nginx"),
                true,
                List.of()
        );
    }
}
