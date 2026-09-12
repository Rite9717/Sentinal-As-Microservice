package com.sentinal.monitoring.service;

import com.sentinal.monitoring.dto.MetricValues;
import com.sentinal.monitoring.dto.ServiceHealthResult;
import com.sentinal.monitoring.model.LatestMetrics;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

public final class RecoveryEvidence {

    private RecoveryEvidence() {
    }

    public static String snapshot(
            MetricValues metrics,
            ServiceHealthResult health,
            int consecutiveFailures,
            LocalDateTime detectedAt
    ) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("detectedAt", detectedAt);
        values.put("serviceName", health == null ? null : health.serviceName());
        values.put("serviceStatus", health == null || health.status() == null ? null : health.status().name());
        values.put("consecutiveFailures", consecutiveFailures);
        if (metrics != null) {
            values.put("cpuUsage", metrics.getCpuUsage());
            values.put("memoryUsage", metrics.getMemoryUsage());
            values.put("diskUsage", metrics.getDiskUsage());
            values.put("metricsValid", metrics.getValid());
        }
        return render(values);
    }

    public static String snapshot(LatestMetrics metrics) {
        if (metrics == null) {
            return null;
        }
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("collectedAt", metrics.getCollectedAt());
        values.put("cpuUsage", metrics.getCpuUsage());
        values.put("memoryUsage", metrics.getMemoryUsage());
        values.put("diskUsage", metrics.getDiskUsage());
        values.put("metricsValid", metrics.getValid());
        return render(values);
    }

    private static String render(Map<String, Object> values) {
        return values.entrySet().stream()
                .filter(entry -> entry.getValue() != null)
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining(" "));
    }
}
