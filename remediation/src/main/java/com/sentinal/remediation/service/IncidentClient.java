package com.sentinal.remediation.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Service
public class IncidentClient {

    private final RestClient restClient;
    private final String incidentServiceUrl;
    private final String internalApiToken;

    public IncidentClient(
            RestClient restClient,
            @Value("${sentinal.services.incident-service-url:http://localhost:8084}") String incidentServiceUrl,
            @Value("${sentinal.internal.api-token}") String internalApiToken
    ) {
        this.restClient = restClient;
        this.incidentServiceUrl = incidentServiceUrl;
        this.internalApiToken = internalApiToken;
    }

    public void markRemediating(Long incidentId, Long remediationTaskId) {
        if (incidentId == null || remediationTaskId == null) {
            return;
        }
        restClient.put()
                .uri(incidentServiceUrl + "/api/incidents/internal/{incidentId}", incidentId)
                .header("X-Internal-Token", internalApiToken)
                .body(Map.of("remediationTaskId", remediationTaskId, "status", "REMEDIATING"))
                .retrieve()
                .toBodilessEntity();
    }
}
