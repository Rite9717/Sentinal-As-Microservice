package com.sentinal.monitoring.dto;

import com.sentinal.monitoring.model.ServiceHealthStatus;

public record ServiceHealthResult(
        String serviceName,
        ServiceHealthStatus status,
        Double activeValue,
        String errorMessage
) {

    public static ServiceHealthResult healthy(String serviceName, Double activeValue) {
        return new ServiceHealthResult(serviceName, ServiceHealthStatus.HEALTHY, activeValue, null);
    }

    public static ServiceHealthResult unhealthy(String serviceName, Double activeValue) {
        return new ServiceHealthResult(serviceName, ServiceHealthStatus.UNHEALTHY, activeValue, null);
    }

    public static ServiceHealthResult unknown(String serviceName, String errorMessage) {
        return new ServiceHealthResult(serviceName, ServiceHealthStatus.UNKNOWN, null, errorMessage);
    }
}
