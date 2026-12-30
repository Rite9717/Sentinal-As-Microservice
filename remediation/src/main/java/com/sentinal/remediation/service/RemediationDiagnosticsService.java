package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.DiagnosticReportDto;
import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.dto.RemediationVerificationResponse;
import com.sentinal.remediation.dto.ServiceDiagnosticsDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class RemediationDiagnosticsService {

    private final RemediationTaskService taskService;
    private final InstanceRemediationContextClient contextClient;
    private final MonitoringVerificationClient monitoringClient;
    private final ReadOnlySsmDiagnosticsCollector ssmDiagnosticsCollector;
    private final AgentClient agentClient;

    public RemediationDiagnosticsService(
            RemediationTaskService taskService,
            InstanceRemediationContextClient contextClient,
            MonitoringVerificationClient monitoringClient,
            ReadOnlySsmDiagnosticsCollector ssmDiagnosticsCollector,
            AgentClient agentClient
    ) {
        this.taskService = taskService;
        this.contextClient = contextClient;
        this.monitoringClient = monitoringClient;
        this.ssmDiagnosticsCollector = ssmDiagnosticsCollector;
        this.agentClient = agentClient;
    }

    public RemediationTaskResponse diagnose(Long taskId) {
        RemediationTaskResponse task = taskService.getTask(taskId);
        InstanceRemediationContextDto context = fetchContextQuietly(task.instanceId());
        String afterEvidence = fetchAfterEvidenceQuietly(task.id());
        ServiceDiagnosticsDto metrics = fetchMetricsQuietly(task.instanceId(), task.serviceName());
        SsmDiagnosticSnapshot ssmSnapshot = ssmDiagnosticsCollector.collect(task, context);

        DiagnosticReportDto report = agentClient.diagnose(task, context, afterEvidence, metrics, ssmSnapshot);
        return taskService.recordDiagnosticReport(task.id(), report);
    }

    public RemediationTaskResponse diagnoseQuietly(Long taskId) {
        try {
            return diagnose(taskId);
        } catch (Exception exception) {
            log.warn("Post-failure diagnostics failed for remediation task {}: {}", taskId, exception.getMessage());
            return taskService.getTask(taskId);
        }
    }

    private InstanceRemediationContextDto fetchContextQuietly(Long instanceId) {
        try {
            return contextClient.getContext(instanceId);
        } catch (Exception exception) {
            log.debug("Unable to fetch remediation context for instance {}: {}", instanceId, exception.getMessage());
            return null;
        }
    }

    private String fetchAfterEvidenceQuietly(Long taskId) {
        try {
            RemediationVerificationResponse verification = taskService.getVerification(taskId);
            return verification == null ? null : verification.afterEvidence();
        } catch (Exception exception) {
            return null;
        }
    }

    private ServiceDiagnosticsDto fetchMetricsQuietly(Long instanceId, String serviceName) {
        try {
            return monitoringClient.getServiceDiagnostics(instanceId, serviceName);
        } catch (Exception exception) {
            log.debug("Unable to fetch Prometheus diagnostics for instance {} service {}: {}",
                    instanceId, serviceName, exception.getMessage());
            return null;
        }
    }
}
