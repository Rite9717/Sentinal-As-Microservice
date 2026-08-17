package com.sentinal.remediation.dto;

import com.sentinal.remediation.model.RemediationActorType;
import com.sentinal.remediation.model.RemediationStatus;

import java.time.LocalDateTime;

public record RemediationStepResponse(
        Long id,
        RemediationStatus fromStatus,
        RemediationStatus toStatus,
        RemediationActorType actorType,
        String actorId,
        String message,
        LocalDateTime createdAt
) {
}
