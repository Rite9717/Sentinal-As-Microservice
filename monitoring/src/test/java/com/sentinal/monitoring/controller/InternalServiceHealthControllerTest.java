package com.sentinal.monitoring.controller;

import com.sentinal.monitoring.dto.RemediationContextDto;
import com.sentinal.monitoring.dto.ServiceDiagnosticsResult;
import com.sentinal.monitoring.dto.ServiceHealthResult;
import com.sentinal.monitoring.model.LatestMetrics;
import com.sentinal.monitoring.model.ServiceHealthStatus;
import com.sentinal.monitoring.service.InstanceClient;
import com.sentinal.monitoring.service.LatestMetricsService;
import com.sentinal.monitoring.service.PrometheusService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class InternalServiceHealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InstanceClient instanceClient;

    @MockitoBean
    private PrometheusService prometheusService;

    @MockitoBean
    private LatestMetricsService latestMetricsService;

    @Test
    void rejectsVerificationProbeWithoutInternalToken() throws Exception {
        mockMvc.perform(get("/api/monitoring/internal/instances/1/services/nginx/health"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsPrometheusServiceHealthForTrustedRequest() throws Exception {
        when(instanceClient.getRemediationContext(1L)).thenReturn(context(List.of("nginx")));
        when(prometheusService.collectSystemdServiceHealth("http://prometheus:9090", "nginx"))
                .thenReturn(ServiceHealthResult.healthy("nginx", 1.0));
        LatestMetrics latest = new LatestMetrics();
        latest.setCpuUsage(41.2);
        latest.setMemoryUsage(62.5);
        latest.setDiskUsage(18.0);
        when(latestMetricsService.findByInstanceDbId(1L)).thenReturn(latest);

        mockMvc.perform(get("/api/monitoring/internal/instances/1/services/nginx/health")
                        .header("X-Internal-Token", "test-internal-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceName").value("nginx"))
                .andExpect(jsonPath("$.status").value("HEALTHY"))
                .andExpect(jsonPath("$.activeValue").value(1.0))
                .andExpect(jsonPath("$.cpuUsage").value(41.2))
                .andExpect(jsonPath("$.memoryUsage").value(62.5))
                .andExpect(jsonPath("$.diskUsage").value(18.0));
    }

    @Test
    void rejectsServiceThatIsNotAllowlisted() throws Exception {
        when(instanceClient.getRemediationContext(1L)).thenReturn(context(List.of("nginx")));

        mockMvc.perform(get("/api/monitoring/internal/instances/1/services/sshd/health")
                        .header("X-Internal-Token", "test-internal-token"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void returnsPrometheusServiceDiagnosticsForTrustedRequest() throws Exception {
        when(instanceClient.getRemediationContext(1L)).thenReturn(context(List.of("nginx")));
        LatestMetrics latest = new LatestMetrics();
        latest.setCpuUsage(91.0);
        latest.setMemoryUsage(84.0);
        latest.setDiskUsage(55.0);
        when(latestMetricsService.findByInstanceDbId(1L)).thenReturn(latest);
        when(prometheusService.collectServiceDiagnostics("http://prometheus:9090", "nginx", 91.0, 84.0, 55.0))
                .thenReturn(new ServiceDiagnosticsResult(
                        "nginx",
                        ServiceHealthStatus.UNHEALTHY,
                        0.0,
                        1.0,
                        0.0,
                        91.0,
                        84.0,
                        55.0,
                        4.2,
                        3.8,
                        2.0,
                        1200.0,
                        65536.0,
                        null,
                        java.time.LocalDateTime.now()
                ));

        mockMvc.perform(get("/api/monitoring/internal/instances/1/services/nginx/diagnostics")
                        .header("X-Internal-Token", "test-internal-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceName").value("nginx"))
                .andExpect(jsonPath("$.serviceStatus").value("UNHEALTHY"))
                .andExpect(jsonPath("$.oomKills15m").value(2.0))
                .andExpect(jsonPath("$.load1m").value(4.2));
    }

    private RemediationContextDto context(List<String> allowedServices) {
        return new RemediationContextDto(
                1L,
                "i-1234567890abcdef0",
                7L,
                "123456789012",
                "us-east-1",
                "arn:aws:iam::123456789012:role/SentinalRole",
                "external-id",
                "UP",
                "READY_FOR_MONITORING",
                "http://prometheus:9090",
                "CONNECTED",
                null,
                true,
                "MANUAL_APPROVAL",
                allowedServices,
                true,
                List.of()
        );
    }
}
