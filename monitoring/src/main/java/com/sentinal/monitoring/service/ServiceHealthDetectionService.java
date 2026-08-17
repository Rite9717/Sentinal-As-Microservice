package com.sentinal.monitoring.service;

import com.sentinal.monitoring.dto.RemediationContextDto;
import com.sentinal.monitoring.dto.ServiceFailureEvent;
import com.sentinal.monitoring.dto.ServiceHealthResult;
import com.sentinal.monitoring.model.MonitoredServiceHealth;
import com.sentinal.monitoring.model.ServiceHealthStatus;
import com.sentinal.monitoring.repository.MonitoredServiceHealthRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
public class ServiceHealthDetectionService {

    private final MonitoredServiceHealthRepository repository;
    private final int requiredConsecutiveFailures;

    public ServiceHealthDetectionService(
            MonitoredServiceHealthRepository repository,
            @Value("${sentinal.monitoring.service-health.consecutive-failures:3}")
            int requiredConsecutiveFailures
    ) {
        if (requiredConsecutiveFailures < 1) {
            throw new IllegalArgumentException("consecutive-failures must be at least 1");
        }
        this.repository = repository;
        this.requiredConsecutiveFailures = requiredConsecutiveFailures;
    }

    @Transactional
    public Optional<ServiceFailureEvent> observe(
            RemediationContextDto context,
            ServiceHealthResult result
    ) {
        MonitoredServiceHealth health = repository
                .findForUpdate(context.instanceDbId(), result.serviceName())
                .orElseGet(() -> newHealth(context, result.serviceName()));
        LocalDateTime now = LocalDateTime.now();

        health.setEc2InstanceId(context.ec2InstanceId());
        health.setOwnerUserId(context.ownerUserId());
        health.setLastStatus(result.status());
        health.setLastCheckedAt(now);
        health.setUpdatedAt(now);
        health.setLastError(result.errorMessage());

        if (result.status() == ServiceHealthStatus.UNKNOWN) {
            repository.save(health);
            return Optional.empty();
        }

        if (result.status() == ServiceHealthStatus.HEALTHY) {
            resetEpisode(health);
            repository.save(health);
            return Optional.empty();
        }

        if (health.getConsecutiveFailures() == 0) {
            health.setEpisodeStartedAt(now);
            health.setEpisodeKey(buildEpisodeKey(context.instanceDbId(), result.serviceName()));
            health.setRemediationDispatched(false);
            health.setRemediationTaskId(null);
        }
        health.setConsecutiveFailures(health.getConsecutiveFailures() + 1);
        if (health.getConsecutiveFailures() >= requiredConsecutiveFailures
                && !health.isRemediationDispatched()) {
            health.setDispatchPending(true);
        }
        repository.save(health);

        if (!health.isDispatchPending()) {
            return Optional.empty();
        }
        return Optional.of(toEvent(health));
    }

    @Transactional
    public void markDispatched(ServiceFailureEvent event, Long remediationTaskId) {
        MonitoredServiceHealth health = repository
                .findForUpdate(event.instanceDbId(), event.serviceName())
                .orElseThrow(() -> new IllegalStateException("Service health episode no longer exists"));
        if (!event.eventKey().equals(health.getEpisodeKey())) {
            return;
        }
        health.setDispatchPending(false);
        health.setRemediationDispatched(true);
        health.setRemediationTaskId(remediationTaskId);
        health.setUpdatedAt(LocalDateTime.now());
        repository.save(health);
    }

    private MonitoredServiceHealth newHealth(RemediationContextDto context, String serviceName) {
        LocalDateTime now = LocalDateTime.now();
        MonitoredServiceHealth health = new MonitoredServiceHealth();
        health.setInstanceDbId(context.instanceDbId());
        health.setEc2InstanceId(context.ec2InstanceId());
        health.setOwnerUserId(context.ownerUserId());
        health.setServiceName(serviceName);
        health.setLastStatus(ServiceHealthStatus.UNKNOWN);
        health.setConsecutiveFailures(0);
        health.setDispatchPending(false);
        health.setRemediationDispatched(false);
        health.setLastCheckedAt(now);
        health.setUpdatedAt(now);
        return health;
    }

    private void resetEpisode(MonitoredServiceHealth health) {
        health.setConsecutiveFailures(0);
        health.setEpisodeKey(null);
        health.setEpisodeStartedAt(null);
        health.setDispatchPending(false);
        health.setRemediationDispatched(false);
        health.setRemediationTaskId(null);
        health.setLastError(null);
    }

    private ServiceFailureEvent toEvent(MonitoredServiceHealth health) {
        return new ServiceFailureEvent(
                health.getEpisodeKey(),
                health.getInstanceDbId(),
                health.getEc2InstanceId(),
                health.getOwnerUserId(),
                health.getServiceName(),
                health.getConsecutiveFailures(),
                health.getEpisodeStartedAt()
        );
    }

    private String buildEpisodeKey(Long instanceDbId, String serviceName) {
        return "service-health:" + instanceDbId + ":" + serviceName + ":" + UUID.randomUUID();
    }
}
