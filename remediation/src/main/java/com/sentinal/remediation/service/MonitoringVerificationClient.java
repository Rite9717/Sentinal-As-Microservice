package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.ServiceDiagnosticsDto;
import com.sentinal.remediation.dto.ServiceHealthVerificationDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class MonitoringVerificationClient {

    private final RestClient restClient;
    private final String monitoringServiceUrl;
    private final String internalApiToken;

    public MonitoringVerificationClient(
            RestClient restClient,
            @Value("${sentinal.services.monitoring-service-url}") String monitoringServiceUrl,
            @Value("${sentinal.internal.api-token}") String internalApiToken
    ) {
        this.restClient = restClient;
        this.monitoringServiceUrl = monitoringServiceUrl;
        this.internalApiToken = internalApiToken;
    }

    public ServiceHealthVerificationDto getServiceHealth(Long instanceId, String serviceName) {
        ServiceHealthVerificationDto result = restClient.get()
                .uri(
                        monitoringServiceUrl
                                + "/api/monitoring/internal/instances/{instanceId}/services/{serviceName}/health",
                        instanceId,
                        serviceName
                )
                .header("X-Internal-Token", internalApiToken)
                .retrieve()
                .body(ServiceHealthVerificationDto.class);
        if (result == null) {
            throw new IllegalStateException("Monitoring service returned an empty verification response");
        }
        return result;
    }

    public ServiceDiagnosticsDto getServiceDiagnostics(Long instanceId, String serviceName) {
        return restClient.get()
                .uri(
                        monitoringServiceUrl
                                + "/api/monitoring/internal/instances/{instanceId}/services/{serviceName}/diagnostics",
                        instanceId,
                        serviceName
                )
                .header("X-Internal-Token", internalApiToken)
                .retrieve()
                .body(ServiceDiagnosticsDto.class);
    }
}
