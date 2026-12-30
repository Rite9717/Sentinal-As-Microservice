package com.sentinal.remediation.dto;

import java.time.LocalDateTime;

public record ServiceDiagnosticsDto(
        String serviceName,
        String serviceStatus,
        Double activeValue,
        Double failedStateValue,
        Double activatingStateValue,
        Double cpuUsage,
        Double memoryUsage,
        Double diskUsage,
        Double load1m,
        Double load5m,
        Double oomKills15m,
        Double openFileDescriptors,
        Double maxFileDescriptors,
        String errorMessage,
        LocalDateTime collectedAt
) {
}
