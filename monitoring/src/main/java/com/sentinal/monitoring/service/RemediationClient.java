package com.sentinal.monitoring.service;

import com.sentinal.monitoring.dto.CreateRemediationTaskRequest;
import com.sentinal.monitoring.dto.RemediationTaskDto;
import com.sentinal.monitoring.dto.ServiceFailureEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.format.DateTimeFormatter;

@Service
public class RemediationClient {

    private final RestClient restClient;

    @Value("${sentinal.services.remediation-service-url}")
    private String remediationServiceUrl;

    @Value("${sentinal.internal.api-token}")
    private String internalApiToken;

    public RemediationClient(RestClient restClient) {
        this.restClient = restClient;
    }

    public DispatchResult createServiceRecoveryTask(
            ServiceFailureEvent event,
            Long incidentId,
            String beforeEvidence
    ) {
        CreateRemediationTaskRequest request = new CreateRemediationTaskRequest(
                event.eventKey(),
                event.instanceDbId(),
                incidentId,
                event.serviceName(),
                "SERVICE_UNHEALTHY",
                event.serviceName() + " failed " + event.consecutiveFailures()
                        + " consecutive Prometheus health checks",
                event.episodeStartedAt() == null
                        ? null
                        : DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(event.episodeStartedAt()),
                beforeEvidence
        );

        try {
            RemediationTaskDto task = restClient.post()
                    .uri(remediationServiceUrl + "/api/remediations/internal/tasks")
                    .header("X-Internal-Token", internalApiToken)
                    .body(request)
                    .retrieve()
                    .body(RemediationTaskDto.class);
            if (task == null || task.id() == null) {
                throw new IllegalStateException("Remediation service returned an empty task response");
            }
            return new DispatchResult(task.id(), false);
        } catch (HttpClientErrorException exception) {
            if (exception.getStatusCode() == HttpStatus.CONFLICT) {
                RemediationTaskDto existing = getTaskByEventKey(event.eventKey());
                return new DispatchResult(existing.id(), true);
            }
            throw exception;
        }
    }

    private RemediationTaskDto getTaskByEventKey(String eventKey) {
        RemediationTaskDto task = restClient.get()
                .uri(
                        remediationServiceUrl
                                + "/api/remediations/internal/tasks/by-event-key?eventKey={eventKey}",
                        eventKey
                )
                .header("X-Internal-Token", internalApiToken)
                .retrieve()
                .body(RemediationTaskDto.class);
        if (task == null || task.id() == null) {
            throw new IllegalStateException("Existing remediation task could not be resolved");
        }
        return task;
    }

    public record DispatchResult(Long remediationTaskId, boolean alreadyExists) {
    }
}
