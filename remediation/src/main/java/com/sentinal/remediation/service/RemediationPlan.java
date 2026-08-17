package com.sentinal.remediation.service;

import com.sentinal.remediation.model.RemediationRisk;
import com.sentinal.remediation.model.RunbookKey;

public record RemediationPlan(
        RunbookKey runbookKey,
        String runbookVersion,
        RemediationRisk risk,
        boolean approvalRequired,
        String reason
) {
}
