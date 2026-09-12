package com.sentinal.remediation.dto;

import java.util.List;

public record AgentResolutionPlan(
        String summary,
        String agentAction,
        List<String> humanInterventions
) {
    public String joinedInterventions() {
        if (humanInterventions == null || humanInterventions.isEmpty()) {
            return null;
        }
        return String.join("\n", humanInterventions);
    }
}
