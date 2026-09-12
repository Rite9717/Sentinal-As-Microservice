package com.sentinal.monitoring.dto;

public record CreateIncidentRequest(
        String eventKey,
        Long instanceId,
        Long ownerUserId,
        String serviceName,
        String eventType,
        String triggerReason,
        String detectedAt,
        String evidenceSnapshot
) {
}
