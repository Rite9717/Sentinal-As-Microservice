package com.sentinal.monitoring.service;

import com.sentinal.monitoring.dto.InstanceDto;
import com.sentinal.monitoring.dto.MetricValues;
import com.sentinal.monitoring.model.LatestMetrics;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MonitoringCollectionService {

    private final InstanceClient instanceClient;
    private final PrometheusService prometheusService;
    private final LatestMetricsService latestMetricsService;

    public MonitoringCollectionService(
            InstanceClient instanceClient,
            PrometheusService prometheusService,
            LatestMetricsService latestMetricsService
    ) {
        this.instanceClient = instanceClient;
        this.prometheusService = prometheusService;
        this.latestMetricsService = latestMetricsService;
    }

    public LatestMetrics collectNow(Long instanceDbId, Long ownerUserId) {
        InstanceDto instance = instanceClient.getMonitoringInstance(instanceDbId);
        if (instance == null || !ownerUserId.equals(instance.getOwnerUserId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Instance not found");
        }
        if (!"READY_FOR_MONITORING".equals(instance.getOnboardingState())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Complete monitoring verification before collecting metrics");
        }

        MetricValues values = prometheusService.collectMetrics(instance);
        return latestMetricsService.upsert(instance, values);
    }
}
