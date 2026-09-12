package com.sentinal.remediation.dto;

public record ServiceHealthVerificationDto(
        String serviceName,
        String status,
        Double activeValue,
        String errorMessage,
        Double cpuUsage,
        Double memoryUsage,
        Double diskUsage
) {
    public ServiceHealthVerificationDto(
            String serviceName,
            String status,
            Double activeValue,
            String errorMessage
    ) {
        this(serviceName, status, activeValue, errorMessage, null, null, null);
    }
}
