package com.sentinal.remediation.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
        name = "remediation_task",
        uniqueConstraints = @UniqueConstraint(name = "uk_remediation_task_event_key", columnNames = "event_key"),
        indexes = {
                @Index(name = "idx_remediation_task_instance_status", columnList = "instance_id,status"),
                @Index(name = "idx_remediation_task_owner", columnList = "owner_user_id")
        }
)
public class RemediationTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_key", nullable = false, length = 200)
    private String eventKey;

    @Column(name = "instance_id", nullable = false)
    private Long instanceId;

    @Column(name = "incident_id")
    private Long incidentId;

    @Column(name = "owner_user_id", nullable = false)
    private Long ownerUserId;

    @Column(name = "service_name", nullable = false, length = 100)
    private String serviceName;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 50)
    private RemediationEventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "runbook_key", nullable = false, length = 80)
    private RunbookKey runbookKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk", nullable = false, length = 20)
    private RemediationRisk risk;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    private RemediationStatus status;

    @Column(name = "trigger_reason", nullable = false, length = 1000)
    private String triggerReason;

    @Column(name = "runbook_version", nullable = false, length = 40)
    private String runbookVersion;

    @Column(name = "approval_required", nullable = false)
    private boolean approvalRequired;

    @Column(name = "planning_reason", nullable = false, length = 1000)
    private String planningReason;

    @Column(name = "aws_execution_id", length = 200)
    private String awsExecutionId;

    @Column(name = "failure_reason", length = 2000)
    private String failureReason;

    @Column(name = "detected_at")
    private LocalDateTime detectedAt;

    @Column(name = "before_evidence", columnDefinition = "TEXT")
    private String beforeEvidence;

    @Column(name = "execution_attempt_count", nullable = false)
    private int executionAttemptCount = 0;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "execution_started_at")
    private LocalDateTime executionStartedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "agent_acted", nullable = false)
    private boolean agentActed;

    @Column(name = "agent_summary", columnDefinition = "TEXT")
    private String agentSummary;

    @Column(name = "human_interventions", columnDefinition = "TEXT")
    private String humanInterventions;

    @Column(name = "diagnostic_report", columnDefinition = "TEXT")
    private String diagnosticReport;

    @Column(name = "diagnosed_at")
    private LocalDateTime diagnosedAt;

    @Version
    private Long version;
}
