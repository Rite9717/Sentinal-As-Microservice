package com.sentinal.monitoring.service;

import com.sentinal.monitoring.dto.CreateIncidentRequest;
import com.sentinal.monitoring.dto.IncidentDto;
import com.sentinal.monitoring.dto.ServiceFailureEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.format.DateTimeFormatter;
import java.util.Map;

@Service
public class IncidentClient {

    private final RestClient restClient;

    @Value("${sentinal.services.incident-service-url}")
    private String incidentServiceUrl;

    @Value("${sentinal.internal.api-token}")
    private String internalApiToken;

    public IncidentClient(RestClient restClient) {
        this.restClient = restClient;
    }

    public Long createServiceIncident(ServiceFailureEvent event, String evidenceSnapshot) {
        CreateIncidentRequest request = new CreateIncidentRequest(
                event.eventKey(),
                event.instanceDbId(),
                event.ownerUserId(),
                event.serviceName(),
                "SERVICE_UNHEALTHY",
                event.serviceName() + " failed " + event.consecutiveFailures()
                        + " consecutive Prometheus health checks",
                event.episodeStartedAt() == null
                        ? null
                        : DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(event.episodeStartedAt()),
                evidenceSnapshot
        );

        try {
            IncidentDto incident = restClient.post()
                    .uri(incidentServiceUrl + "/api/incidents/internal")
                    .header("X-Internal-Token", internalApiToken)
                    .body(request)
                    .retrieve()
                    .body(IncidentDto.class);
            if (incident == null || incident.id() == null) {
                throw new IllegalStateException("Incident service returned an empty incident response");
            }
            return incident.id();
        } catch (HttpClientErrorException exception) {
            if (exception.getStatusCode() == HttpStatus.CONFLICT
                    || exception.getStatusCode() == HttpStatus.OK) {
                return getIncidentIdByEventKey(event.eventKey());
            }
            throw exception;
        }
    }

    public void markRemediating(Long incidentId, Long remediationTaskId) {
        restClient.put()
                .uri(incidentServiceUrl + "/api/incidents/internal/{incidentId}", incidentId)
                .header("X-Internal-Token", internalApiToken)
                .body(Map.of("remediationTaskId", remediationTaskId, "status", "REMEDIATING"))
                .retrieve()
                .toBodilessEntity();
    }

    private Long getIncidentIdByEventKey(String eventKey) {
        IncidentDto incident = restClient.get()
                .uri(
                        incidentServiceUrl + "/api/incidents/internal/by-event-key?eventKey={eventKey}",
                        eventKey
                )
                .header("X-Internal-Token", internalApiToken)
                .retrieve()
                .body(IncidentDto.class);
        if (incident == null || incident.id() == null) {
            throw new IllegalStateException("Existing incident could not be resolved");
        }
        return incident.id();
    }
}
