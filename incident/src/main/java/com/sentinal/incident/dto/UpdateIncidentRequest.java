package com.sentinal.incident.dto;

import com.sentinal.incident.model.IncidentStatus;

public record UpdateIncidentRequest(
        Long remediationTaskId,
        IncidentStatus status
) {
}
