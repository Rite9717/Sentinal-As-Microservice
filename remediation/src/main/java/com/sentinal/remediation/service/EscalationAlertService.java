package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.DiagnosticReportDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class EscalationAlertService {

    private final RestClient restClient;
    private final String webhookUrl;

    @Autowired
    public EscalationAlertService(
            @Value("${sentinal.alerts.webhook-url:}") String webhookUrl
    ) {
        this(defaultRestClient(), webhookUrl);
    }

    EscalationAlertService(RestClient restClient, String webhookUrl) {
        this.restClient = restClient;
        this.webhookUrl = webhookUrl == null ? "" : webhookUrl.trim();
    }

    public void notifyEscalated(RemediationTaskResponse task) {
        if (task == null || webhookUrl.isBlank()) {
            return;
        }
        try {
            restClient.post()
                    .uri(webhookUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(buildPayload(task))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception exception) {
            log.warn("Escalation webhook delivery failed for task {}: {}", task.id(), exception.getMessage());
        }
    }

    static Map<String, Object> buildPayload(RemediationTaskResponse task) {
        DiagnosticReportDto report = task.diagnosticReport();
        String rootCause = report == null ? null : report.probableRootCause();
        String tailoredSummary = report == null ? null : report.tailoredSummary();
        String riskLevel = report != null && report.dependencyImpact() != null
                ? report.dependencyImpact().cascadingRiskLevel()
                : null;
        List<String> downstream = report != null && report.dependencyImpact() != null
                && report.dependencyImpact().downstreamDependents() != null
                ? report.dependencyImpact().downstreamDependents()
                : List.of();

        StringBuilder text = new StringBuilder();
        text.append("[Sentinal Escalation] Task #").append(task.id())
                .append(" for service ").append(task.serviceName())
                .append(" (instance #").append(task.instanceId()).append(") requires human review.");
        if (riskLevel != null) {
            text.append(" Cascading risk: ").append(riskLevel).append(".");
        }
        if (rootCause != null && !rootCause.isBlank()) {
            text.append(" Root cause: ").append(rootCause).append(".");
        }
        if (tailoredSummary != null && !tailoredSummary.isBlank()) {
            text.append(" ").append(tailoredSummary);
        } else if (task.failureReason() != null && !task.failureReason().isBlank()) {
            text.append(" Reason: ").append(task.failureReason());
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("event", "REMEDIATION_ESCALATED");
        payload.put("text", text.toString());
        payload.put("taskId", task.id());
        payload.put("instanceId", task.instanceId());
        payload.put("incidentId", task.incidentId());
        payload.put("serviceName", task.serviceName());
        payload.put("status", task.status() == null ? null : task.status().name());
        payload.put("failureReason", task.failureReason());
        payload.put("probableRootCause", rootCause);
        payload.put("cascadingRiskLevel", riskLevel);
        payload.put("downstreamDependents", downstream);
        payload.put("tailoredSummary", tailoredSummary);
        return payload;
    }

    private static RestClient defaultRestClient() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(3));
        return RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }
}
