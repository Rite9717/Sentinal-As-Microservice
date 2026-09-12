package com.sentinal.incident.dto;

import com.sentinal.incident.model.IncidentStatus;

import java.time.LocalDateTime;

public record IncidentResponse(
        Long id,
        String eventKey,
        Long instanceId,
        Long ownerUserId,
        String serviceName,
        String eventType,
        IncidentStatus status,
        String triggerReason,
        String evidenceSnapshot,
        Long remediationTaskId,
        LocalDateTime detectedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
