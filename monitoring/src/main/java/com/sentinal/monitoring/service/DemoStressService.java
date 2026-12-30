package com.sentinal.monitoring.service;

import com.sentinal.monitoring.dto.DemoStressResult;
import com.sentinal.monitoring.dto.InstanceDto;
import com.sentinal.monitoring.dto.MetricValues;
import com.sentinal.monitoring.dto.RemediationContextDto;
import com.sentinal.monitoring.dto.ServiceFailureEvent;
import com.sentinal.monitoring.dto.ServiceHealthResult;
import com.sentinal.monitoring.model.LatestMetrics;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@Service
public class DemoStressService {

    public static final MetricValues STRESSED_METRICS = MetricValues.builder()
            .cpuUsage(96.4)
            .memoryUsage(88.2)
            .diskUsage(71.5)
            .valid(true)
            .errorMessage(null)
            .build();

    private final InstanceClient instanceClient;
    private final LatestMetricsService latestMetricsService;
    private final ServiceHealthDetectionService serviceHealthDetectionService;
    private final ServiceFailureDispatchService dispatchService;
    private final int requiredConsecutiveFailures;

    public DemoStressService(
            InstanceClient instanceClient,
            LatestMetricsService latestMetricsService,
            ServiceHealthDetectionService serviceHealthDetectionService,
            ServiceFailureDispatchService dispatchService,
            @Value("${sentinal.monitoring.service-health.consecutive-failures:3}")
            int requiredConsecutiveFailures
    ) {
        this.instanceClient = instanceClient;
        this.latestMetricsService = latestMetricsService;
        this.serviceHealthDetectionService = serviceHealthDetectionService;
        this.dispatchService = dispatchService;
        this.requiredConsecutiveFailures = requiredConsecutiveFailures;
    }

    public DemoStressResult stress(Long instanceDbId, Long ownerUserId) {
        InstanceDto instance = instanceClient.getMonitoringInstance(instanceDbId);
        if (instance == null || !ownerUserId.equals(instance.getOwnerUserId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Instance not found");
        }
        if (!"READY_FOR_MONITORING".equals(instance.getOnboardingState())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Complete monitoring verification before simulating stress"
            );
        }

        RemediationContextDto context = instanceClient.getRemediationContext(instanceDbId);
        if (context == null || !context.readyForRemediation()) {
            List<String> reasons = context == null || context.blockingReasons() == null
                    ? List.of("Remediation policy is not ready")
                    : context.blockingReasons();
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This instance is not ready for recovery: " + String.join("; ", reasons)
            );
        }

        String serviceName = firstAllowlistedService(context);
        serviceHealthDetectionService.observe(context, ServiceHealthResult.healthy(serviceName, 1.0));

        LatestMetrics metrics = latestMetricsService.upsert(instance, STRESSED_METRICS);
        ServiceHealthResult unhealthy = ServiceHealthResult.unhealthy(serviceName, 0.0)
                .withMetrics(
                        STRESSED_METRICS.getCpuUsage(),
                        STRESSED_METRICS.getMemoryUsage(),
                        STRESSED_METRICS.getDiskUsage()
                );

        Optional<ServiceFailureEvent> event = Optional.empty();
        for (int attempt = 0; attempt < requiredConsecutiveFailures; attempt++) {
            event = serviceHealthDetectionService.observe(context, unhealthy);
        }
        ServiceFailureEvent failure = event.orElseThrow(() -> new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Stress did not reach the consecutive-failure threshold"
        ));

        ServiceFailureDispatchService.DispatchOutcome outcome = dispatchService.dispatch(
                failure,
                STRESSED_METRICS,
                unhealthy
        );
        if (outcome.error() != null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Metrics were recorded but dispatch failed: " + outcome.error()
            );
        }

        return new DemoStressResult(
                metrics,
                outcome.incidentId(),
                outcome.remediationTaskId(),
                serviceName,
                failure.consecutiveFailures(),
                failure.eventKey(),
                serviceName + " failed " + failure.consecutiveFailures()
                        + " consecutive health checks. Sentinal opened an incident and the allowlisted "
                        + "RESTART_SYSTEMD_SERVICE task."
        );
    }

    private String firstAllowlistedService(RemediationContextDto context) {
        if (context.allowedSystemdServices() == null || context.allowedSystemdServices().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No systemd service is allowlisted");
        }
        return context.allowedSystemdServices().get(0);
    }
}
