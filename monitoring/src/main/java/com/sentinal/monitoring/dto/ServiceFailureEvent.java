package com.sentinal.monitoring.dto;

import java.time.LocalDateTime;

public record ServiceFailureEvent(
        String eventKey,
        Long instanceDbId,
        String ec2InstanceId,
        Long ownerUserId,
        String serviceName,
        int consecutiveFailures,
        LocalDateTime episodeStartedAt
) {
}
