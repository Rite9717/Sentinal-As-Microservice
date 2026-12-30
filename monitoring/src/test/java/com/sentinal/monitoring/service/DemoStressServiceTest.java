package com.sentinal.monitoring.service;

import com.sentinal.monitoring.dto.DemoStressResult;
import com.sentinal.monitoring.dto.InstanceDto;
import com.sentinal.monitoring.dto.RemediationContextDto;
import com.sentinal.monitoring.dto.ServiceFailureEvent;
import com.sentinal.monitoring.dto.ServiceHealthResult;
import com.sentinal.monitoring.model.LatestMetrics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DemoStressServiceTest {

    @Mock
    private InstanceClient instanceClient;

    @Mock
    private LatestMetricsService latestMetricsService;

    @Mock
    private ServiceHealthDetectionService serviceHealthDetectionService;

    @Mock
    private ServiceFailureDispatchService dispatchService;

    private DemoStressService service;

    @BeforeEach
    void setUp() {
        service = new DemoStressService(
                instanceClient,
                latestMetricsService,
                serviceHealthDetectionService,
                dispatchService,
                3
        );
    }

    @Test
    void stressRecordsThreeFailuresAndDispatchesRecovery() {
        InstanceDto instance = readyInstance();
        RemediationContextDto context = readyContext();
        LatestMetrics stored = new LatestMetrics();
        stored.setCpuUsage(96.4);
        ServiceFailureEvent event = new ServiceFailureEvent(
                "service-health:11:nginx:stress",
                11L,
                "i-demo-interview",
                7L,
                "nginx",
                3,
                LocalDateTime.now()
        );
        when(instanceClient.getMonitoringInstance(11L)).thenReturn(instance);
        when(instanceClient.getRemediationContext(11L)).thenReturn(context);
        when(latestMetricsService.upsert(instance, DemoStressService.STRESSED_METRICS)).thenReturn(stored);
        when(serviceHealthDetectionService.observe(eq(context), any(ServiceHealthResult.class)))
                .thenReturn(Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(event));
        when(dispatchService.dispatch(eq(event), eq(DemoStressService.STRESSED_METRICS), any(ServiceHealthResult.class)))
                .thenReturn(new ServiceFailureDispatchService.DispatchOutcome(81L, 42L, false, null));

        DemoStressResult result = service.stress(11L, 7L);

        assertThat(result.incidentId()).isEqualTo(81L);
        assertThat(result.remediationTaskId()).isEqualTo(42L);
        assertThat(result.serviceName()).isEqualTo("nginx");
        assertThat(result.summary()).contains("RESTART_SYSTEMD_SERVICE");
        verify(serviceHealthDetectionService, times(4)).observe(eq(context), any(ServiceHealthResult.class));
    }

    @Test
    void stressRejectsAnInstanceThatIsNotReadyForRecovery() {
        when(instanceClient.getMonitoringInstance(11L)).thenReturn(readyInstance());
        when(instanceClient.getRemediationContext(11L)).thenReturn(new RemediationContextDto(
                11L,
                "i-demo-interview",
                7L,
                "123456789012",
                "us-east-1",
                null,
                null,
                "UP",
                "READY_FOR_MONITORING",
                "http://demo.invalid/prometheus",
                "NOT_VERIFIED",
                null,
                false,
                "DISABLED",
                List.of(),
                false,
                List.of("Remediation is disabled")
        ));

        assertThatThrownBy(() -> service.stress(11L, 7L))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Remediation is disabled");
    }

    private InstanceDto readyInstance() {
        InstanceDto instance = new InstanceDto();
        instance.setId(11L);
        instance.setOwnerUserId(7L);
        instance.setInstanceId("i-demo-interview");
        instance.setOnboardingState("READY_FOR_MONITORING");
        return instance;
    }

    private RemediationContextDto readyContext() {
        return new RemediationContextDto(
                11L,
                "i-demo-interview",
                7L,
                "123456789012",
                "us-east-1",
                "arn:aws:iam::123456789012:role/SentinalInterviewDemo",
                "sentinal-interview-demo",
                "UP",
                "READY_FOR_MONITORING",
                "http://demo.invalid/prometheus",
                "CONNECTED",
                LocalDateTime.now(),
                true,
                "MANUAL_APPROVAL",
                List.of("nginx"),
                true,
                List.of()
        );
    }
}
