package com.sentinal.monitoring.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
public class MonitoringMetrics {

    private final MeterRegistry registry;
    private final Timer cycleDuration;

    public MonitoringMetrics(MeterRegistry registry) {
        this.registry = registry;
        this.cycleDuration = Timer.builder("sentinal.monitoring.cycle.duration")
                .description("Duration of a monitoring scheduler cycle")
                .publishPercentileHistogram()
                .register(registry);
    }

    public long startCycle() {
        return System.nanoTime();
    }

    public void finishCycle(long startedAt, boolean successful) {
        cycleDuration.record(System.nanoTime() - startedAt, TimeUnit.NANOSECONDS);
        counter("sentinal.monitoring.cycles", "outcome", successful ? "success" : "failure").increment();
    }

    public void recordInstanceCollection(boolean valid) {
        counter("sentinal.monitoring.instance.collections", "valid", Boolean.toString(valid)).increment();
    }

    public void recordInstanceFailure() {
        counter("sentinal.monitoring.instance.failures", "outcome", "failure").increment();
    }

    public void recordRemediationDispatch(boolean duplicate) {
        counter("sentinal.monitoring.remediation.dispatches", "result", duplicate ? "duplicate" : "created").increment();
    }

    public void recordRemediationDispatchFailure() {
        counter("sentinal.monitoring.remediation.dispatches", "result", "failure").increment();
    }

    private Counter counter(String name, String tagName, String tagValue) {
        return Counter.builder(name).tag(tagName, tagValue).register(registry);
    }
}
