package com.sentinal.instance.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
        name = "instance_remediation_policy",
        uniqueConstraints = @UniqueConstraint(name = "uk_remediation_policy_instance", columnNames = "instance_id"),
        indexes = @Index(name = "idx_remediation_policy_enabled", columnList = "enabled")
)
public class InstanceRemediationPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "instance_id", nullable = false)
    private InstanceEntity instance;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Enumerated(EnumType.STRING)
    @Column(name = "profile", nullable = false, length = 40)
    private RemediationProfile profile = RemediationProfile.DISABLED;

    @Enumerated(EnumType.STRING)
    @Column(name = "ssm_connection_state", nullable = false, length = 40)
    private SsmConnectionState ssmConnectionState = SsmConnectionState.NOT_VERIFIED;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "instance_remediation_allowed_service",
            joinColumns = @JoinColumn(name = "policy_id")
    )
    @Column(name = "service_name", nullable = false, length = 100)
    private Set<String> allowedSystemdServices = new LinkedHashSet<>();

    @Column(name = "ssm_verified_at")
    private LocalDateTime ssmVerifiedAt;

    @Column(name = "ssm_error", length = 1000)
    private String ssmError;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
