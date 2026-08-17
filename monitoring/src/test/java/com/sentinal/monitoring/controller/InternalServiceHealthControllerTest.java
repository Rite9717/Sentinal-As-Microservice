package com.sentinal.monitoring.controller;

import com.sentinal.monitoring.dto.RemediationContextDto;
import com.sentinal.monitoring.dto.ServiceHealthResult;
import com.sentinal.monitoring.service.InstanceClient;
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

    @Test
    void rejectsVerificationProbeWithoutInternalToken() throws Exception {
        mockMvc.perform(get("/api/monitoring/internal/instances/1/services/nginx/health"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsPrometheusServiceHealthForTrustedRequest() throws Exception {
        when(instanceClient.getRemediationContext(1L)).thenReturn(context());
        when(prometheusService.collectSystemdServiceHealth("http://prometheus:9090", "nginx"))
                .thenReturn(ServiceHealthResult.healthy("nginx", 1.0));

        mockMvc.perform(get("/api/monitoring/internal/instances/1/services/nginx/health")
                        .header("X-Internal-Token", "test-internal-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceName").value("nginx"))
                .andExpect(jsonPath("$.status").value("HEALTHY"))
                .andExpect(jsonPath("$.activeValue").value(1.0));
    }

    private RemediationContextDto context() {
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
                false,
                "DISABLED",
                List.of(),
                false,
                List.of("Remediation disabled after execution")
        );
    }
}
