package com.sentinal.remediation.dto;

import com.sentinal.remediation.model.RemediationActorType;
import com.sentinal.remediation.model.RemediationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TransitionRemediationTaskRequest(
        @NotNull RemediationStatus targetStatus,
        @NotBlank @Size(max = 1000) String message,
        RemediationActorType actorType,
        @Size(max = 150) String actorId
) {
}
