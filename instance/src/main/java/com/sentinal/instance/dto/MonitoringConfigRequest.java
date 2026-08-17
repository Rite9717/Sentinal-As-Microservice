package com.sentinal.instance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class MonitoringConfigRequest
{
    @NotBlank(message = "Prometheus URL is required")
    @Pattern(regexp = "https?://.+", message = "Prometheus URL must start with http:// or https://")
    private String prometheusUrl;

    @NotBlank(message = "Grafana URL is required")
    @Pattern(regexp = "https?://.+", message = "Grafana URL must start with http:// or https://")
    private String grafanaUrl;

    private String nodeExporterStatus;
}
