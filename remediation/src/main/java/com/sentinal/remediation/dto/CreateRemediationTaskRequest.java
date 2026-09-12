package com.sentinal.remediation.dto;

import com.sentinal.remediation.model.RemediationEventType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record CreateRemediationTaskRequest(
        @NotBlank @Size(max = 200) String eventKey,
        @NotNull Long instanceId,
        Long incidentId,
        @NotBlank @Size(max = 100)
        @Pattern(regexp = "[a-zA-Z0-9_.@-]+", message = "serviceName contains unsupported characters")
        String serviceName,
        @NotNull RemediationEventType eventType,
        @NotBlank @Size(max = 1000) String triggerReason,
        LocalDateTime detectedAt,
        @Size(max = 8000) String beforeEvidence
) {
}
