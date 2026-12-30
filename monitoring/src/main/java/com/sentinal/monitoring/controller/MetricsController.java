package com.sentinal.monitoring.controller;

import com.sentinal.monitoring.dto.DemoStressResult;
import com.sentinal.monitoring.model.LatestMetrics;
import com.sentinal.monitoring.service.DemoStressService;
import com.sentinal.monitoring.service.LatestMetricsService;
import com.sentinal.monitoring.service.MonitoringCollectionService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/metrics")
public class MetricsController {

    private final LatestMetricsService latestMetricsService;
    private final MonitoringCollectionService collectionService;
    private final DemoStressService demoStressService;

    public MetricsController(
            LatestMetricsService latestMetricsService,
            MonitoringCollectionService collectionService,
            DemoStressService demoStressService
    ) {
        this.latestMetricsService = latestMetricsService;
        this.collectionService = collectionService;
        this.demoStressService = demoStressService;
    }

    @GetMapping("/instances/{instanceDbId}/latest")
    public LatestMetrics latest(@PathVariable Long instanceDbId, @AuthenticationPrincipal Jwt jwt) {
        return latestMetricsService.getOwnedLatest(instanceDbId, currentUserId(jwt));
    }

    @PostMapping("/instances/{instanceDbId}/collect")
    public LatestMetrics collect(@PathVariable Long instanceDbId, @AuthenticationPrincipal Jwt jwt) {
        return collectionService.collectNow(instanceDbId, currentUserId(jwt));
    }

    @PostMapping("/instances/{instanceDbId}/stress")
    public DemoStressResult stress(@PathVariable Long instanceDbId, @AuthenticationPrincipal Jwt jwt) {
        return demoStressService.stress(instanceDbId, currentUserId(jwt));
    }

    private Long currentUserId(Jwt jwt) {
        if (jwt == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required");
        }
        Number userId = jwt.getClaim("userId");
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token does not contain userId");
        }
        return userId.longValue();
    }
}
