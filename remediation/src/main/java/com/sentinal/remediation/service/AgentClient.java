package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.AgentResolutionPlan;
import com.sentinal.remediation.dto.DiagnosticReportDto;
import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.dto.ServiceDiagnosticsDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AgentClient {

    private final RestClient restClient;
    private final String aiUrl;

    public AgentClient(
            RestClient restClient,
            @Value("${sentinal.agent.ai-url:http://localhost:8000}") String aiUrl
    ) {
        this.restClient = restClient;
        this.aiUrl = aiUrl;
    }

    public AgentResolutionPlan resolve(RemediationTaskResponse task) {
        try {
            AgentResolutionPlan plan = restClient.post()
                    .uri(aiUrl + "/api/ai/agent/resolve")
                    .body(payload(task))
                    .retrieve()
                    .body(AgentResolutionPlan.class);
            if (plan != null && plan.summary() != null) {
                return plan;
            }
        } catch (Exception ignored) {
            // Fall through to the local allowlisted plan.
        }
        return fallback(task);
    }

    public DiagnosticReportDto diagnose(
            RemediationTaskResponse task,
            InstanceRemediationContextDto context,
            String afterEvidence,
            ServiceDiagnosticsDto metrics,
            SsmDiagnosticSnapshot ssmSnapshot
    ) {
        try {
            DiagnosticReportDto report = restClient.post()
                    .uri(aiUrl + "/api/ai/agent/diagnose")
                    .body(diagnosticPayload(task, context, afterEvidence, metrics, ssmSnapshot))
                    .retrieve()
                    .body(DiagnosticReportDto.class);
            if (report != null && report.tailoredSummary() != null) {
                return report;
            }
        } catch (Exception ignored) {
            // Fall through to local deterministic diagnostic fallback.
        }
        return diagnosticFallback(task, ssmSnapshot);
    }

    static DiagnosticReportDto diagnosticFallback(
            RemediationTaskResponse task,
            SsmDiagnosticSnapshot ssmSnapshot
    ) {
        List<String> downstream = ssmSnapshot != null && ssmSnapshot.reverseDependencies() != null
                ? ssmSnapshot.reverseDependencies()
                : List.of();
        List<String> upstream = ssmSnapshot != null && ssmSnapshot.forwardDependencies() != null
                ? ssmSnapshot.forwardDependencies()
                : List.of();
        String riskLevel = downstream.isEmpty() ? "MEDIUM" : "CATASTROPHIC";
        String service = task.serviceName() == null ? "service" : task.serviceName();
        String blastSummary = downstream.isEmpty()
                ? "No reverse systemd dependents were reported for " + service + "."
                : "Downstream services depend on " + service + ": " + String.join(", ", downstream)
                + ". Any disruptive action can cause cascading failures.";

        return new DiagnosticReportDto(
                true,
                false,
                service + " did not recover after the restart attempt. "
                        + (task.failureReason() != null ? task.failureReason() : "Inspect service logs and Prometheus metrics."),
                "Unresolved failure after restart (AI diagnostic service unavailable; local summary generated)",
                List.of(new DiagnosticReportDto.DiagnosticFindingDto(
                        "Failure reason",
                        "Stored task failure state",
                        task.failureReason() != null ? task.failureReason() : "No failure reason recorded"
                )),
                new DiagnosticReportDto.DependencyImpactDto(
                        upstream,
                        downstream,
                        riskLevel,
                        blastSummary
                ),
                List.of(new DiagnosticReportDto.RecommendedActionDto(
                        "Inspect systemd unit logs (read-only)",
                        "systemctl status " + service + " --no-pager -l && journalctl -u " + service + " -n 120 --no-pager",
                        "LOW",
                        "Read-only log check; safe to execute.",
                        true,
                        true,
                        List.of("Verify root cause before issuing another restart.")
                )),
                "Diagnostic advisory only: Sentinal will not execute AI-suggested commands automatically.",
                "deterministic-fallback"
        );
    }

    private Map<String, Object> diagnosticPayload(
            RemediationTaskResponse task,
            InstanceRemediationContextDto context,
            String afterEvidence,
            ServiceDiagnosticsDto metrics,
            SsmDiagnosticSnapshot ssmSnapshot
    ) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("taskId", task.id());
        body.put("instanceId", task.instanceId());
        body.put("ec2InstanceId", context == null ? null : context.ec2InstanceId());
        body.put("incidentId", task.incidentId());
        body.put("serviceName", task.serviceName());
        body.put("eventType", task.eventType() == null ? null : task.eventType().name());
        body.put("status", task.status() == null ? null : task.status().name());
        body.put("runbookKey", task.runbookKey() == null ? null : task.runbookKey().name());
        body.put("triggerReason", task.triggerReason());
        body.put("failureReason", task.failureReason());
        body.put("beforeEvidence", task.beforeEvidence());
        body.put("afterEvidence", afterEvidence);
        body.put("allowedServices", context == null || context.allowedSystemdServices() == null
                ? List.of() : context.allowedSystemdServices());
        if (ssmSnapshot != null) {
            body.put("serviceLogs", ssmSnapshot.serviceLogs());
            body.put("ssmStatusOutput", ssmSnapshot.ssmStatusOutput());
            body.put("dmesgOomOutput", ssmSnapshot.dmesgOomOutput());
            body.put("reverseDependencies", ssmSnapshot.reverseDependencies());
            body.put("forwardDependencies", ssmSnapshot.forwardDependencies());
            body.put("logCollectionNote", ssmSnapshot.collectionNote());
        }
        if (metrics != null) {
            Map<String, Object> metricsMap = new LinkedHashMap<>();
            metricsMap.put("serviceStatus", metrics.serviceStatus());
            metricsMap.put("activeValue", metrics.activeValue());
            metricsMap.put("failedStateValue", metrics.failedStateValue());
            metricsMap.put("activatingStateValue", metrics.activatingStateValue());
            metricsMap.put("cpuUsage", metrics.cpuUsage());
            metricsMap.put("memoryUsage", metrics.memoryUsage());
            metricsMap.put("diskUsage", metrics.diskUsage());
            metricsMap.put("load1m", metrics.load1m());
            metricsMap.put("load5m", metrics.load5m());
            metricsMap.put("oomKills15m", metrics.oomKills15m());
            metricsMap.put("openFileDescriptors", metrics.openFileDescriptors());
            metricsMap.put("maxFileDescriptors", metrics.maxFileDescriptors());
            metricsMap.put("errorMessage", metrics.errorMessage());
            body.put("metrics", metricsMap);
        }
        return body;
    }

    static AgentResolutionPlan fallback(RemediationTaskResponse task) {
        if (task.eventType() != null
                && "SERVICE_UNHEALTHY".equals(task.eventType().name())
                && task.runbookKey() != null
                && "RESTART_SYSTEMD_SERVICE".equals(task.runbookKey().name())
                && task.status() != null
                && "WAITING_APPROVAL".equals(task.status().name())) {
            return new AgentResolutionPlan(
                    task.serviceName() + " is unhealthy. The allowlisted systemd restart can run autonomously.",
                    "approve_existing_runbook",
                    List.of(
                            "If AWS execution is disabled, enable it or execute the approved task from the console.",
                            "If the service is still unhealthy after verification, escalate. Do not invent a new command."
                    )
            );
        }
        return new AgentResolutionPlan(
                "No approved autonomous runbook applies. A human should review the evidence.",
                null,
                List.of("Inspect metrics and decide a human recovery. Do not invent a command.")
        );
    }

    private Map<String, Object> payload(RemediationTaskResponse task) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("eventType", task.eventType() == null ? null : task.eventType().name());
        body.put("serviceName", task.serviceName());
        body.put("status", task.status() == null ? null : task.status().name());
        body.put("runbookKey", task.runbookKey() == null ? null : task.runbookKey().name());
        body.put("triggerReason", task.triggerReason());
        body.put("beforeEvidence", task.beforeEvidence());
        body.put("incidentId", task.incidentId());
        body.put("failureReason", task.failureReason());
        return body;
    }
}
