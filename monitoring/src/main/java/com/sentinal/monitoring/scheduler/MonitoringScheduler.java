package com.sentinal.monitoring.scheduler;

import com.sentinal.monitoring.dto.InstanceDto;
import com.sentinal.monitoring.dto.MetricValues;
import com.sentinal.monitoring.dto.RemediationContextDto;
import com.sentinal.monitoring.dto.ServiceFailureEvent;
import com.sentinal.monitoring.dto.ServiceHealthResult;
import com.sentinal.monitoring.observability.CorrelationIdFilter;
import com.sentinal.monitoring.observability.MonitoringMetrics;
import com.sentinal.monitoring.service.IncidentClient;
import com.sentinal.monitoring.service.InstanceClient;
import com.sentinal.monitoring.service.RemediationDispatchService;
import com.sentinal.monitoring.service.LatestMetricsService;
import com.sentinal.monitoring.service.PrometheusService;
import com.sentinal.monitoring.service.RecoveryEvidence;
import com.sentinal.monitoring.service.RemediationClient;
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
    private final IncidentClient incidentClient;
    private final RemediationDispatchService remediationDispatchService;
    private final MonitoringMetrics monitoringMetrics;

    public MonitoringScheduler(
            InstanceClient instanceClient,
            PrometheusService prometheusService,
            LatestMetricsService latestMetricsService,
            ServiceHealthDetectionService serviceHealthDetectionService,
            IncidentClient incidentClient,
            RemediationDispatchService remediationDispatchService,
            MonitoringMetrics monitoringMetrics
    ) {
        this.instanceClient = instanceClient;
        this.prometheusService = prometheusService;
        this.latestMetricsService = latestMetricsService;
        this.serviceHealthDetectionService = serviceHealthDetectionService;
        this.incidentClient = incidentClient;
        this.remediationDispatchService = remediationDispatchService;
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
                    .ifPresent(event -> dispatchRemediation(event, metrics, healthResult));
        }
    }

    private void dispatchRemediation(ServiceFailureEvent event, MetricValues metrics, ServiceHealthResult healthResult) {
        try {
            String beforeEvidence = RecoveryEvidence.snapshot(
                    metrics,
                    healthResult,
                    event.consecutiveFailures(),
                    event.episodeStartedAt()
            );
            Long incidentId = incidentClient.createServiceIncident(event, beforeEvidence);
            RemediationClient.DispatchResult dispatch = remediationDispatchService.dispatch(
                    event,
                    incidentId,
                    beforeEvidence
            );
            if (dispatch.remediationTaskId() != null) {
                try {
                    incidentClient.markRemediating(incidentId, dispatch.remediationTaskId());
                } catch (Exception linkException) {
                    log.warn(
                            "Incident {} was created but could not be linked to remediation task {}: {}",
                            incidentId,
                            dispatch.remediationTaskId(),
                            linkException.getMessage()
                    );
                }
            }
            monitoringMetrics.recordRemediationDispatch(dispatch.alreadyExists());
            serviceHealthDetectionService.markDispatched(event, dispatch.remediationTaskId());
            log.warn(
                    "Remediation task dispatched for instance={} service={} eventKey={} duplicate={}",
                    event.ec2InstanceId(),
                    event.serviceName(),
                    event.eventKey(),
                    dispatch.alreadyExists()
            );
        } catch (Exception exception) {
            monitoringMetrics.recordRemediationDispatchFailure();
            log.error(
                    "Unable to dispatch remediation for instance={} service={} eventKey={}: {}",
                    event.ec2InstanceId(),
                    event.serviceName(),
                    event.eventKey(),
                    exception.getMessage()
            );
        }
    }
}
