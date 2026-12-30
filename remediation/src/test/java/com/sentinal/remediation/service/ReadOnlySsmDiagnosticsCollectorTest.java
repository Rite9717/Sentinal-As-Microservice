package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.model.RemediationEventType;
import com.sentinal.remediation.model.RemediationRisk;
import com.sentinal.remediation.model.RemediationStatus;
import com.sentinal.remediation.model.RunbookKey;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class ReadOnlySsmDiagnosticsCollectorTest {

    @Test
    void parsesSsmDiagnosticSectionsAndDependencies() {
        String output = """
                ===SENTINAL_STATUS===
                ● nginx.service - A high performance web server
                   Active: failed (Result: exit-code)
                ===SENTINAL_LOGS===
                2026-12-11T19:00:00Z nginx[412]: nginx: configuration file /etc/nginx/nginx.conf test failed
                ===SENTINAL_REV_DEPS===
                nginx.service
                api-gateway.service
                frontend-proxy.service
                ===SENTINAL_FWD_DEPS===
                nginx.service
                network.target
                ===SENTINAL_OOM===
                [1234.5] Out of memory: Killed process 412 (nginx)
                """;

        SsmDiagnosticSnapshot snapshot = ReadOnlySsmDiagnosticsCollector.parseOutput(output, "nginx.service");

        assertThat(snapshot.ssmStatusOutput()).contains("Active: failed");
        assertThat(snapshot.serviceLogs()).contains("configuration file /etc/nginx/nginx.conf test failed");
        assertThat(snapshot.reverseDependencies()).containsExactly("api-gateway.service", "frontend-proxy.service");
        assertThat(snapshot.forwardDependencies()).containsExactly("network.target");
        assertThat(snapshot.dmesgOomOutput()).contains("Out of memory");
    }

    @Test
    void skipsAwsCallsWhenExecutionIsDisabled() {
        AwsStsService stsService = mock(AwsStsService.class);
        SsmClientFactory ssmClientFactory = mock(SsmClientFactory.class);
        ReadOnlySsmDiagnosticsCollector collector = new ReadOnlySsmDiagnosticsCollector(
                stsService,
                ssmClientFactory,
                true,
                false,
                1,
                0
        );

        SsmDiagnosticSnapshot snapshot = collector.collect(sampleTask(), sampleContext());

        assertThat(snapshot.serviceLogs()).isNull();
        assertThat(snapshot.collectionNote()).contains("disabled");
        verifyNoInteractions(stsService, ssmClientFactory);
    }

    private RemediationTaskResponse sampleTask() {
        LocalDateTime now = LocalDateTime.now();
        return new RemediationTaskResponse(
                10L, "evt-1", 1L, 2L, 7L, "nginx",
                RemediationEventType.SERVICE_UNHEALTHY,
                RunbookKey.RESTART_SYSTEMD_SERVICE,
                RemediationRisk.MEDIUM,
                RemediationStatus.ESCALATED,
                "nginx unhealthy",
                "1",
                true,
                "plan",
                "cmd-1",
                "Did not recover",
                now,
                "cpu=80",
                1,
                now,
                now,
                now,
                now,
                now,
                false,
                null,
                null,
                List.of()
        );
    }

    private InstanceRemediationContextDto sampleContext() {
        return new InstanceRemediationContextDto(
                1L, "i-123", 7L, "123456789012", "us-east-1",
                "arn:aws:iam::123456789012:role/SentinalRole", "ext-1",
                "UP", "READY_FOR_MONITORING", "http://prom:9090",
                "CONNECTED", null, true, "MANUAL_APPROVAL",
                List.of("nginx"), true, List.of()
        );
    }
}
