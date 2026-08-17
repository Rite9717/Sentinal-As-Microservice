package com.sentinal.remediation.service;

import com.sentinal.remediation.model.RemediationEventType;
import com.sentinal.remediation.model.RemediationRisk;
import com.sentinal.remediation.model.RunbookKey;

public record RunbookDefinition(
        RemediationEventType eventType,
        RunbookKey runbookKey,
        String version,
        RemediationRisk risk,
        boolean approvalRequired,
        String description
) {
}
