package com.sentinal.monitoring.scheduler;

import com.sentinal.monitoring.dto.InstanceDto;
import com.sentinal.monitoring.dto.MetricValues;
import com.sentinal.monitoring.dto.RemediationContextDto;
import com.sentinal.monitoring.dto.ServiceHealthResult;
import com.sentinal.monitoring.observability.CorrelationIdFilter;
import com.sentinal.monitoring.observability.MonitoringMetrics;
import com.sentinal.monitoring.service.InstanceClient;
import com.sentinal.monitoring.service.LatestMetricsService;
import com.sentinal.monitoring.service.PrometheusService;
import com.sentinal.monitoring.service.ServiceFailureDispatchService;
import com.sentinal.monitoring.service.ServiceHealthDetectionService;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@Slf4j
@ConditionalOnProperty(prefix = "sentinal.monitoring", name = "scheduler-enabled", havingValue = "true", matchIfMissing = false)
public class MonitoringScheduler {

    private final InstanceClient instanceClient;
    private final PrometheusService prometheusService;
    private final LatestMetricsService latestMetricsService;
    private final ServiceHealthDetectionService serviceHealthDetectionService;
    private final ServiceFailureDispatchService serviceFailureDispatchService;
    private final MonitoringMetrics monitoringMetrics;

    public MonitoringScheduler(
            InstanceClient instanceClient,
            PrometheusService prometheusService,
            LatestMetricsService latestMetricsService,
            ServiceHealthDetectionService serviceHealthDetectionService,
            ServiceFailureDispatchService serviceFailureDispatchService,
            MonitoringMetrics monitoringMetrics
    ) {
        this.instanceClient = instanceClient;
        this.prometheusService = prometheusService;
        this.latestMetricsService = latestMetricsService;
        this.serviceHealthDetectionService = serviceHealthDetectionService;
        this.serviceFailureDispatchService = serviceFailureDispatchService;
        this.monitoringMetrics = monitoringMetrics;
    }

    @Scheduled(fixedDelayString = "${sentinal.monitoring.fixed-delay-ms}")
    public void monitorReadyInstances()
    {
        MDC.put(CorrelationIdFilter.MDC_KEY, "monitoring-" + UUID.randomUUID());
        long cycleStartedAt = monitoringMetrics.startCycle();
        boolean successful = true;
        try {
            List<InstanceDto> instances = instanceClient.getReadyInstances();

            log.info("Monitoring tick. Ready instances: {}", instances.size());
            for (InstanceDto instance : instances)
            {
                try {
                    monitorInstance(instance);
                } catch (Exception exception) {
                    successful = false;
                    monitoringMetrics.recordInstanceFailure();
                    log.warn("Monitoring failed for {}: {}", instance.getInstanceId(), exception.getMessage());
                }
            }
        }
        catch (Exception e)
        {
            successful = false;
            log.warn("Monitoring tick skipped: {}", e.getMessage());
        } finally {
            monitoringMetrics.finishCycle(cycleStartedAt, successful);
            MDC.remove(CorrelationIdFilter.MDC_KEY);
        }

    }

    private void monitorInstance(InstanceDto instance) {
        MetricValues metrics = prometheusService.collectMetrics(instance);
        monitoringMetrics.recordInstanceCollection(Boolean.TRUE.equals(metrics.getValid()));
        latestMetricsService.upsert(instance, metrics);

        log.info(
                "Metrics collected for {} valid={} cpu={} memory={} disk={}",
                instance.getInstanceId(),
                metrics.getValid(),
                metrics.getCpuUsage(),
                metrics.getMemoryUsage(),
                metrics.getDiskUsage()
        );

        RemediationContextDto context = instanceClient.getRemediationContext(instance.getId());
        if (context == null || !context.readyForRemediation()) {
            return;
        }
        List<String> services = context.allowedSystemdServices() == null
                ? List.of()
                : context.allowedSystemdServices();
        for (String serviceName : services) {
            ServiceHealthResult healthResult = prometheusService.collectSystemdServiceHealth(
                    instance.getPrometheusUrl(),
                    serviceName
            );
            log.info(
                    "Service health instance={} service={} status={} detail={}",
                    instance.getInstanceId(),
                    serviceName,
                    healthResult.status(),
                    healthResult.errorMessage()
            );
            serviceHealthDetectionService.observe(context, healthResult)
                    .ifPresent(event -> serviceFailureDispatchService.dispatch(event, metrics, healthResult));
        }
    }
}
