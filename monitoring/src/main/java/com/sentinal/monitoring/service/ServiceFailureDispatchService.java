package com.sentinal.monitoring.service;

import com.sentinal.monitoring.dto.MetricValues;
import com.sentinal.monitoring.dto.ServiceFailureEvent;
import com.sentinal.monitoring.dto.ServiceHealthResult;
import com.sentinal.monitoring.observability.MonitoringMetrics;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class ServiceFailureDispatchService {

    private final IncidentClient incidentClient;
    private final RemediationDispatchService remediationDispatchService;
    private final ServiceHealthDetectionService serviceHealthDetectionService;
    private final MonitoringMetrics monitoringMetrics;

    public ServiceFailureDispatchService(
            IncidentClient incidentClient,
            RemediationDispatchService remediationDispatchService,
            ServiceHealthDetectionService serviceHealthDetectionService,
            MonitoringMetrics monitoringMetrics
    ) {
        this.incidentClient = incidentClient;
        this.remediationDispatchService = remediationDispatchService;
        this.serviceHealthDetectionService = serviceHealthDetectionService;
        this.monitoringMetrics = monitoringMetrics;
    }

    public DispatchOutcome dispatch(
            ServiceFailureEvent event,
            MetricValues metrics,
            ServiceHealthResult healthResult
    ) {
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
            return new DispatchOutcome(incidentId, dispatch.remediationTaskId(), dispatch.alreadyExists(), null);
        } catch (Exception exception) {
            monitoringMetrics.recordRemediationDispatchFailure();
            log.error(
                    "Unable to dispatch remediation for instance={} service={} eventKey={}: {}",
                    event.ec2InstanceId(),
                    event.serviceName(),
                    event.eventKey(),
                    exception.getMessage()
            );
            return new DispatchOutcome(null, null, false, exception.getMessage());
        }
    }

    public record DispatchOutcome(
            Long incidentId,
            Long remediationTaskId,
            boolean alreadyExists,
            String error
    ) {
    }
}
