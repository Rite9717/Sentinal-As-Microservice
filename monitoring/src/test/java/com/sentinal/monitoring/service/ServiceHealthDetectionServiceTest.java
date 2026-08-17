package com.sentinal.monitoring.service;

import com.sentinal.monitoring.dto.RemediationContextDto;
import com.sentinal.monitoring.dto.ServiceFailureEvent;
import com.sentinal.monitoring.dto.ServiceHealthResult;
import com.sentinal.monitoring.repository.MonitoredServiceHealthRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ServiceHealthDetectionServiceTest {

    @Autowired
    private ServiceHealthDetectionService service;

    @Autowired
    private MonitoredServiceHealthRepository repository;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    @Test
    void dispatchesOnlyAfterThreeConsecutiveFailures() {
        assertThat(observeUnhealthy()).isEmpty();
        assertThat(observeUnhealthy()).isEmpty();

        Optional<ServiceFailureEvent> event = observeUnhealthy();

        assertThat(event).isPresent();
        assertThat(event.orElseThrow().consecutiveFailures()).isEqualTo(3);
    }

    @Test
    void retriesSameEpisodeKeyUntilDispatchSucceeds() {
        observeUnhealthy();
        observeUnhealthy();
        ServiceFailureEvent first = observeUnhealthy().orElseThrow();

        ServiceFailureEvent retry = observeUnhealthy().orElseThrow();

        assertThat(retry.eventKey()).isEqualTo(first.eventKey());
        assertThat(retry.consecutiveFailures()).isEqualTo(4);
    }

    @Test
    void dispatchesOnlyOnceAfterTaskIsAccepted() {
        observeUnhealthy();
        observeUnhealthy();
        ServiceFailureEvent event = observeUnhealthy().orElseThrow();
        service.markDispatched(event, 42L);

        assertThat(observeUnhealthy()).isEmpty();
    }

    @Test
    void healthyObservationClosesEpisodeAndNextFailureGetsNewKey() {
        observeUnhealthy();
        observeUnhealthy();
        ServiceFailureEvent first = observeUnhealthy().orElseThrow();
        service.markDispatched(first, 42L);
        service.observe(context(), ServiceHealthResult.healthy("nginx", 1.0));

        observeUnhealthy();
        observeUnhealthy();
        ServiceFailureEvent second = observeUnhealthy().orElseThrow();

        assertThat(second.eventKey()).isNotEqualTo(first.eventKey());
    }

    @Test
    void unknownObservationDoesNotCountAsFailure() {
        service.observe(context(), ServiceHealthResult.unknown("nginx", "collector missing"));
        assertThat(observeUnhealthy()).isEmpty();
        assertThat(observeUnhealthy()).isEmpty();

        assertThat(observeUnhealthy()).isPresent();
    }

    private Optional<ServiceFailureEvent> observeUnhealthy() {
        return service.observe(context(), ServiceHealthResult.unhealthy("nginx", 0.0));
    }

    private RemediationContextDto context() {
        return new RemediationContextDto(
                1L,
                "i-1234567890abcdef0",
                7L,
                "123456789012",
                "us-east-1",
                "arn:aws:iam::123456789012:role/SentinalRole",
                "external-id",
                "UP",
                "READY_FOR_MONITORING",
                "http://prometheus:9090",
                "CONNECTED",
                null,
                true,
                "MANUAL_APPROVAL",
                List.of("nginx"),
                true,
                List.of()
        );
    }
}
