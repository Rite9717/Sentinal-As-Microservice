package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.AgentResolutionPlan;
import com.sentinal.remediation.dto.RemediationTaskResponse;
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
