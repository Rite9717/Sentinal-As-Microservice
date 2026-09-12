package com.sentinal.remediation.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
        name = "remediation_verification",
        indexes = @Index(name = "idx_remediation_verification_task", columnList = "task_id"),
        uniqueConstraints = @UniqueConstraint(
                name = "uk_remediation_verification_task",
                columnNames = "task_id"
        )
)
public class RemediationVerification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    private RemediationTask task;

    @Column(name = "expected_service_status", length = 50)
    private String expectedServiceStatus;

    @Column(name = "observed_service_status", length = 50)
    private String observedServiceStatus;

    @Column(name = "command_status", length = 50)
    private String commandStatus;

    @Column(name = "command_response_code")
    private Integer commandResponseCode;

    @Column(name = "stabilization_window_seconds", nullable = false)
    private Integer stabilizationWindowSeconds;

    @Column(name = "before_evidence", columnDefinition = "TEXT")
    private String beforeEvidence;

    @Column(name = "after_evidence", columnDefinition = "TEXT")
    private String afterEvidence;

    @Column(name = "passed")
    private Boolean passed;

    @Column(name = "failure_reason", length = 2000)
    private String failureReason;

    @Column(name = "attempt_count", nullable = false)
    private Integer attemptCount;

    @Column(name = "consecutive_healthy_checks", nullable = false)
    private Integer consecutiveHealthyChecks = 0;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "deadline_at", nullable = false)
    private LocalDateTime deadlineAt;

    @Column(name = "last_checked_at")
    private LocalDateTime lastCheckedAt;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;
}
