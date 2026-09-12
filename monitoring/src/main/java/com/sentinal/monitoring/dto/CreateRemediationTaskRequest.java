package com.sentinal.monitoring.dto;

public record CreateRemediationTaskRequest(
        String eventKey,
        Long instanceId,
        Long incidentId,
        String serviceName,
        String eventType,
        String triggerReason,
        String detectedAt,
        String beforeEvidence
) {
}
