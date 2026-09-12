package com.sentinal.monitoring.dto;

import com.sentinal.monitoring.model.ServiceHealthStatus;

public record ServiceHealthResult(
        String serviceName,
        ServiceHealthStatus status,
        Double activeValue,
        String errorMessage,
        Double cpuUsage,
        Double memoryUsage,
        Double diskUsage
) {

    public static ServiceHealthResult healthy(String serviceName, Double activeValue) {
        return new ServiceHealthResult(serviceName, ServiceHealthStatus.HEALTHY, activeValue, null, null, null, null);
    }

    public static ServiceHealthResult unhealthy(String serviceName, Double activeValue) {
        return new ServiceHealthResult(serviceName, ServiceHealthStatus.UNHEALTHY, activeValue, null, null, null, null);
    }

    public static ServiceHealthResult unknown(String serviceName, String errorMessage) {
        return new ServiceHealthResult(serviceName, ServiceHealthStatus.UNKNOWN, null, errorMessage, null, null, null);
    }

    public ServiceHealthResult withMetrics(Double cpu, Double memory, Double disk) {
        return new ServiceHealthResult(serviceName, status, activeValue, errorMessage, cpu, memory, disk);
    }
}
