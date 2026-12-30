package com.sentinal.monitoring.dto;

import com.sentinal.monitoring.model.ServiceHealthStatus;

import java.time.LocalDateTime;

public record ServiceDiagnosticsResult(
        String serviceName,
        ServiceHealthStatus serviceStatus,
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
