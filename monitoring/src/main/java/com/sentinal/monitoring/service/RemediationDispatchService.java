package com.sentinal.monitoring.service;

import com.sentinal.monitoring.dto.ServiceFailureEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class RemediationDispatchService {

    private final RemediationClient remediationClient;
    private final OutboxService outboxService;
    private final String mode;

    public RemediationDispatchService(
            RemediationClient remediationClient,
            OutboxService outboxService,
            @Value("${sentinal.dispatch.mode:http}") String mode
    ) {
        this.remediationClient = remediationClient;
        this.outboxService = outboxService;
        this.mode = mode;
    }

    public RemediationClient.DispatchResult dispatch(
            ServiceFailureEvent event,
            Long incidentId,
            String beforeEvidence
    ) {
        if ("sqs".equalsIgnoreCase(mode)) {
            outboxService.enqueue(event, incidentId, beforeEvidence);
            return new RemediationClient.DispatchResult(null, false);
        }
        return remediationClient.createServiceRecoveryTask(event, incidentId, beforeEvidence);
    }
}
