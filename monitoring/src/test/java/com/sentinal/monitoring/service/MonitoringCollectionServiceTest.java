package com.sentinal.monitoring.service;

import com.sentinal.monitoring.dto.InstanceDto;
import com.sentinal.monitoring.dto.MetricValues;
import com.sentinal.monitoring.model.LatestMetrics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MonitoringCollectionServiceTest {

    @Mock
    private InstanceClient instanceClient;

    @Mock
    private PrometheusService prometheusService;

    @Mock
    private LatestMetricsService latestMetricsService;

    private MonitoringCollectionService service;

    @BeforeEach
    void setUp() {
        service = new MonitoringCollectionService(instanceClient, prometheusService, latestMetricsService);
    }

    @Test
    void collectNowCollectsAndPersistsMetricsForReadyOwnedInstance() {
        InstanceDto instance = readyInstance(11L, 7L);
        MetricValues values = MetricValues.builder()
                .cpuUsage(42.5)
                .memoryUsage(61.0)
                .diskUsage(53.2)
                .valid(true)
                .build();
        LatestMetrics saved = new LatestMetrics();
        saved.setInstanceDbId(11L);
        saved.setOwnerUserId(7L);
        saved.setCpuUsage(42.5);

        when(instanceClient.getMonitoringInstance(11L)).thenReturn(instance);
        when(prometheusService.collectMetrics(instance)).thenReturn(values);
        when(latestMetricsService.upsert(instance, values)).thenReturn(saved);

        LatestMetrics result = service.collectNow(11L, 7L);

        assertSame(saved, result);
        verify(prometheusService).collectMetrics(instance);
        verify(latestMetricsService).upsert(instance, values);
    }

    @Test
    void collectNowHidesAnInstanceOwnedByAnotherUser() {
        InstanceDto instance = readyInstance(11L, 99L);
        when(instanceClient.getMonitoringInstance(11L)).thenReturn(instance);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.collectNow(11L, 7L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(prometheusService, never()).collectMetrics(instance);
    }

    @Test
    void collectNowRejectsAnInstanceBeforeMonitoringVerification() {
        InstanceDto instance = readyInstance(11L, 7L);
        instance.setOnboardingState("IAM_ROLE_VERIFIED");
        when(instanceClient.getMonitoringInstance(11L)).thenReturn(instance);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.collectNow(11L, 7L)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(prometheusService, never()).collectMetrics(instance);
    }

    @Test
    void collectNowUsesSyntheticMetricsForTheInterviewDemo() {
        InstanceDto instance = readyInstance(11L, 7L);
        instance.setInstanceId("i-demo-interview");
        LatestMetrics saved = new LatestMetrics();
        saved.setCpuUsage(18.4);
        when(instanceClient.getMonitoringInstance(11L)).thenReturn(instance);
        when(latestMetricsService.upsert(instance, MonitoringCollectionService.demoHealthyMetrics())).thenReturn(saved);

        LatestMetrics result = service.collectNow(11L, 7L);

        assertSame(saved, result);
        verify(prometheusService, never()).collectMetrics(instance);
    }

    private InstanceDto readyInstance(Long id, Long ownerUserId) {
        InstanceDto instance = new InstanceDto();
        instance.setId(id);
        instance.setOwnerUserId(ownerUserId);
        instance.setInstanceId("i-0abc1234def567890");
        instance.setRegion("us-east-1");
        instance.setOnboardingState("READY_FOR_MONITORING");
        instance.setPrometheusUrl("http://prometheus.internal:9090");
        return instance;
    }
}
