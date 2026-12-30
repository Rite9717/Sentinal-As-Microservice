package com.sentinal.monitoring.dto;

import com.sentinal.monitoring.model.LatestMetrics;

public record DemoStressResult(
        LatestMetrics metrics,
        Long incidentId,
        Long remediationTaskId,
        String serviceName,
        int consecutiveFailures,
        String eventKey,
        String summary
) {
}
