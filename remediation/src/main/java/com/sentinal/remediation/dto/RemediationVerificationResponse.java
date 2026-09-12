package com.sentinal.remediation.dto;

import java.time.LocalDateTime;

public record RemediationVerificationResponse(
        Long id,
        Long taskId,
        String expectedServiceStatus,
        String observedServiceStatus,
        String commandStatus,
        Integer commandResponseCode,
        Integer stabilizationWindowSeconds,
        String beforeEvidence,
        String afterEvidence,
        Boolean passed,
        String failureReason,
        Integer attemptCount,
        Integer consecutiveHealthyChecks,
        LocalDateTime startedAt,
        LocalDateTime deadlineAt,
        LocalDateTime lastCheckedAt,
        LocalDateTime verifiedAt
) {
}
