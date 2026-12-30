package com.sentinal.remediation.dto;

import com.sentinal.remediation.model.RemediationEventType;
import com.sentinal.remediation.model.RemediationRisk;
import com.sentinal.remediation.model.RemediationStatus;
import com.sentinal.remediation.model.RunbookKey;

import java.time.LocalDateTime;
import java.util.List;

public record RemediationTaskResponse(
        Long id,
        String eventKey,
        Long instanceId,
        Long incidentId,
        Long ownerUserId,
        String serviceName,
        RemediationEventType eventType,
        RunbookKey runbookKey,
        RemediationRisk risk,
        RemediationStatus status,
        String triggerReason,
        String runbookVersion,
        boolean approvalRequired,
        String planningReason,
        String awsExecutionId,
        String failureReason,
        LocalDateTime detectedAt,
        String beforeEvidence,
        int executionAttemptCount,
        LocalDateTime requestedAt,
        LocalDateTime updatedAt,
        LocalDateTime approvedAt,
        LocalDateTime executionStartedAt,
        LocalDateTime completedAt,
        boolean agentActed,
        String agentSummary,
        String humanInterventions,
        List<RemediationStepResponse> steps,
        DiagnosticReportDto diagnosticReport,
        LocalDateTime diagnosedAt
) {
    public RemediationTaskResponse(
            Long id,
            String eventKey,
            Long instanceId,
            Long incidentId,
            Long ownerUserId,
            String serviceName,
            RemediationEventType eventType,
            RunbookKey runbookKey,
            RemediationRisk risk,
            RemediationStatus status,
            String triggerReason,
            String runbookVersion,
            boolean approvalRequired,
            String planningReason,
            String awsExecutionId,
            String failureReason,
            LocalDateTime detectedAt,
            String beforeEvidence,
            int executionAttemptCount,
            LocalDateTime requestedAt,
            LocalDateTime updatedAt,
            LocalDateTime approvedAt,
            LocalDateTime executionStartedAt,
            LocalDateTime completedAt,
            boolean agentActed,
            String agentSummary,
            String humanInterventions,
            List<RemediationStepResponse> steps
    ) {
        this(
                id, eventKey, instanceId, incidentId, ownerUserId, serviceName,
                eventType, runbookKey, risk, status, triggerReason, runbookVersion,
                approvalRequired, planningReason, awsExecutionId, failureReason,
                detectedAt, beforeEvidence, executionAttemptCount, requestedAt,
                updatedAt, approvedAt, executionStartedAt, completedAt,
                agentActed, agentSummary, humanInterventions, steps,
                null, null
        );
    }
}
