package com.sentinal.remediation.observability;

import com.sentinal.remediation.model.RemediationStatus;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class RemediationMetrics {

    private final MeterRegistry registry;

    public RemediationMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    public void recordTransition(RemediationStatus from, RemediationStatus to) {
        Counter.builder("sentinal.remediation.transitions")
                .description("Remediation task lifecycle transitions")
                .tag("from", from == null ? "NONE" : from.name())
                .tag("to", to == null ? "NONE" : to.name())
                .register(registry)
                .increment();
    }
}
