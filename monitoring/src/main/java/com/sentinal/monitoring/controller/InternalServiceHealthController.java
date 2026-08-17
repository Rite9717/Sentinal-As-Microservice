package com.sentinal.monitoring.controller;

import com.sentinal.monitoring.dto.RemediationContextDto;
import com.sentinal.monitoring.dto.ServiceHealthResult;
import com.sentinal.monitoring.service.InstanceClient;
import com.sentinal.monitoring.service.PrometheusService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/monitoring/internal/instances")
public class InternalServiceHealthController {

    private static final Pattern SAFE_SERVICE_NAME = Pattern.compile("[a-zA-Z0-9_.@-]+");

    private final InstanceClient instanceClient;
    private final PrometheusService prometheusService;

    public InternalServiceHealthController(
            InstanceClient instanceClient,
            PrometheusService prometheusService
    ) {
        this.instanceClient = instanceClient;
        this.prometheusService = prometheusService;
    }

    @GetMapping("/{instanceId}/services/{serviceName}/health")
    public ServiceHealthResult getServiceHealth(
            @PathVariable Long instanceId,
            @PathVariable String serviceName
    ) {
        RemediationContextDto context = instanceClient.getRemediationContext(instanceId);
        if (context == null || context.instanceDbId() == null || !context.instanceDbId().equals(instanceId)) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid instance context response");
        }
        if (!SAFE_SERVICE_NAME.matcher(serviceName).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsafe service name");
        }
        if (context.prometheusUrl() == null || context.prometheusUrl().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Prometheus is not configured");
        }
        return prometheusService.collectSystemdServiceHealth(context.prometheusUrl(), serviceName);
    }
}
