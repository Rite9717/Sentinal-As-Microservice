package com.sentinal.monitoring.model;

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
        name = "monitored_service_health",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_service_health_instance_service",
                columnNames = {"instance_db_id", "service_name"}
        ),
        indexes = @Index(
                name = "idx_service_health_dispatch",
                columnList = "dispatch_pending,remediation_dispatched"
        )
)
public class MonitoredServiceHealth {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "instance_db_id", nullable = false)
    private Long instanceDbId;

    @Column(name = "ec2_instance_id", nullable = false, length = 30)
    private String ec2InstanceId;

    @Column(name = "owner_user_id", nullable = false)
    private Long ownerUserId;

    @Column(name = "service_name", nullable = false, length = 100)
    private String serviceName;

    @Enumerated(EnumType.STRING)
    @Column(name = "last_status", nullable = false, length = 20)
    private ServiceHealthStatus lastStatus;

    @Column(name = "consecutive_failures", nullable = false)
    private int consecutiveFailures;

    @Column(name = "episode_key", length = 200)
    private String episodeKey;

    @Column(name = "episode_started_at")
    private LocalDateTime episodeStartedAt;

    @Column(name = "dispatch_pending", nullable = false)
    private boolean dispatchPending;

    @Column(name = "remediation_dispatched", nullable = false)
    private boolean remediationDispatched;

    @Column(name = "remediation_task_id")
    private Long remediationTaskId;

    @Column(name = "last_error", length = 1000)
    private String lastError;

    @Column(name = "last_checked_at", nullable = false)
    private LocalDateTime lastCheckedAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    private Long version;
}
