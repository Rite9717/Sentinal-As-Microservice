package com.sentinal.monitoring.service;

import com.sentinal.monitoring.dto.InstanceDto;
import com.sentinal.monitoring.dto.MetricValues;
import com.sentinal.monitoring.dto.ServiceDiagnosticsResult;
import com.sentinal.monitoring.dto.ServiceHealthResult;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;
import java.util.Map;

@Service
public class PrometheusService {

    private final RestClient restClient;

    public PrometheusService(RestClient restClient) {
        this.restClient = restClient;
    }

    public MetricValues collectMetrics(InstanceDto instance) {
        try {
            if (instance.getPrometheusUrl() == null || instance.getPrometheusUrl().isBlank()) {
                return MetricValues.builder()
                        .valid(false)
                        .errorMessage("Prometheus URL is not configured")
                        .build();
            }

            Double cpu = query(instance.getPrometheusUrl(),
                    "100 * (1 - avg(rate(node_cpu_seconds_total{mode=\"idle\"}[5m])))");

            Double memory = query(instance.getPrometheusUrl(),
                    "100 * (1 - (node_memory_MemAvailable_bytes / node_memory_MemTotal_bytes))");

            Double disk = query(instance.getPrometheusUrl(),
                    "100 * (1 - (node_filesystem_avail_bytes{mountpoint=\"/\",fstype!=\"tmpfs\"} / node_filesystem_size_bytes{mountpoint=\"/\",fstype!=\"tmpfs\"}))");

            return MetricValues.builder()
                    .cpuUsage(cpu)
                    .memoryUsage(memory)
                    .diskUsage(disk)
                    .valid(cpu != null || memory != null || disk != null)
                    .build();

        } catch (Exception exception) {
            return MetricValues.builder()
                    .valid(false)
                    .errorMessage(exception.getMessage())
                    .build();
        }
    }

    public ServiceHealthResult collectSystemdServiceHealth(
            String prometheusUrl,
            String serviceName
    ) {
        if (prometheusUrl == null || prometheusUrl.isBlank()) {
            return ServiceHealthResult.unknown(serviceName, "Prometheus URL is not configured");
        }

        String unitName = serviceName.endsWith(".service")
                ? serviceName
                : serviceName + ".service";
        String promql = "node_systemd_unit_state{name=\"" + unitName
                + "\",state=\"active\"}";
        try {
            Double activeValue = query(prometheusUrl, promql);
            if (activeValue == null) {
                return ServiceHealthResult.unknown(
                        serviceName,
                        "No node_systemd_unit_state series was returned for " + unitName
                );
            }
            return activeValue >= 1.0
                    ? ServiceHealthResult.healthy(serviceName, activeValue)
                    : ServiceHealthResult.unhealthy(serviceName, activeValue);
        } catch (Exception exception) {
            return ServiceHealthResult.unknown(serviceName, exception.getMessage());
        }
    }

    public ServiceDiagnosticsResult collectServiceDiagnostics(
            String prometheusUrl,
            String serviceName,
            Double fallbackCpu,
            Double fallbackMemory,
            Double fallbackDisk
    ) {
        ServiceHealthResult health = collectSystemdServiceHealth(prometheusUrl, serviceName);
        if (prometheusUrl == null || prometheusUrl.isBlank()) {
            return new ServiceDiagnosticsResult(
                    serviceName,
                    health.status(),
                    health.activeValue(),
                    null,
                    null,
                    fallbackCpu,
                    fallbackMemory,
                    fallbackDisk,
                    null,
                    null,
                    null,
                    null,
                    null,
                    health.errorMessage(),
                    LocalDateTime.now()
            );
        }

        String unitName = serviceName.endsWith(".service") ? serviceName : serviceName + ".service";
        Double cpu = safeQuery(prometheusUrl, "100 * (1 - avg(rate(node_cpu_seconds_total{mode=\"idle\"}[5m])))");
        Double memory = safeQuery(prometheusUrl, "100 * (1 - (node_memory_MemAvailable_bytes / node_memory_MemTotal_bytes))");
        Double disk = safeQuery(prometheusUrl, "100 * (1 - (node_filesystem_avail_bytes{mountpoint=\"/\",fstype!=\"tmpfs\"} / node_filesystem_size_bytes{mountpoint=\"/\",fstype!=\"tmpfs\"}))");
        Double failedState = safeQuery(prometheusUrl, "node_systemd_unit_state{name=\"" + unitName + "\",state=\"failed\"}");
        Double activatingState = safeQuery(prometheusUrl, "node_systemd_unit_state{name=\"" + unitName + "\",state=\"activating\"}");
        Double load1m = safeQuery(prometheusUrl, "node_load1");
        Double load5m = safeQuery(prometheusUrl, "node_load5");
        Double oomKills15m = safeQuery(prometheusUrl, "increase(node_vmstat_oom_kill[15m])");
        Double openFds = safeQuery(prometheusUrl, "node_filefd_allocated");
        Double maxFds = safeQuery(prometheusUrl, "node_filefd_maximum");

        return new ServiceDiagnosticsResult(
                serviceName,
                health.status(),
                health.activeValue(),
                failedState,
                activatingState,
                cpu != null ? cpu : fallbackCpu,
                memory != null ? memory : fallbackMemory,
                disk != null ? disk : fallbackDisk,
                load1m,
                load5m,
                oomKills15m,
                openFds,
                maxFds,
                health.errorMessage(),
                LocalDateTime.now()
        );
    }

    private Double safeQuery(String prometheusUrl, String promql) {
        try {
            return query(prometheusUrl, promql);
        } catch (Exception exception) {
            return null;
        }
    }

    private Double query(String prometheusUrl, String promql) {
        Map response = restClient.get()
                .uri(prometheusUrl.replaceAll("/+$", "") + "/api/v1/query?query={query}", promql)
                .retrieve()
                .body(Map.class);

        try {
            if (response == null) {
                return null;
            }
            Map data = (Map) response.get("data");
            var result = (java.util.List<?>) data.get("result");

            if (result == null || result.isEmpty()) {
                return null;
            }

            Map first = (Map) result.get(0);
            var value = (java.util.List<?>) first.get("value");

            return Double.parseDouble(value.get(1).toString());
        } catch (Exception exception) {
            return null;
        }
    }
}
