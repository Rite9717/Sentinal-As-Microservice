package com.sentinal.remediation.service;

import com.sentinal.remediation.exception.RemediationPolicyViolationException;
import com.sentinal.remediation.model.RemediationEventType;
import com.sentinal.remediation.model.RemediationRisk;
import com.sentinal.remediation.model.RunbookKey;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class RunbookRegistry {

    private final Map<RemediationEventType, RunbookDefinition> runbooks = Map.of(
            RemediationEventType.SERVICE_UNHEALTHY,
            new RunbookDefinition(
                    RemediationEventType.SERVICE_UNHEALTHY,
                    RunbookKey.RESTART_SYSTEMD_SERVICE,
                    "1",
                    RemediationRisk.MEDIUM,
                    true,
                    "Restart an allowlisted systemd service through AWS Systems Manager"
            )
    );

    public RunbookDefinition requireFor(RemediationEventType eventType) {
        RunbookDefinition definition = runbooks.get(eventType);
        if (definition == null) {
            throw new RemediationPolicyViolationException("No approved runbook exists for event type " + eventType);
        }
        return definition;
    }
}
