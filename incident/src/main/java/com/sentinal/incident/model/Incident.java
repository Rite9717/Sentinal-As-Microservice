package com.sentinal.incident.model;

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
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
        name = "incident",
        uniqueConstraints = @UniqueConstraint(name = "uk_incident_event_key", columnNames = "event_key"),
        indexes = {
                @Index(name = "idx_incident_owner", columnList = "owner_user_id"),
                @Index(name = "idx_incident_instance_status", columnList = "instance_id,status")
        }
)
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_key", nullable = false, length = 200)
    private String eventKey;

    @Column(name = "instance_id", nullable = false)
    private Long instanceId;

    @Column(name = "owner_user_id", nullable = false)
    private Long ownerUserId;

    @Column(name = "service_name", nullable = false, length = 100)
    private String serviceName;

    @Column(name = "event_type", nullable = false, length = 50)
    private String eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    private IncidentStatus status;

    @Column(name = "trigger_reason", nullable = false, length = 1000)
    private String triggerReason;

    @Column(name = "evidence_snapshot", columnDefinition = "TEXT")
    private String evidenceSnapshot;

    @Column(name = "remediation_task_id")
    private Long remediationTaskId;

    @Column(name = "detected_at", nullable = false)
    private LocalDateTime detectedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
