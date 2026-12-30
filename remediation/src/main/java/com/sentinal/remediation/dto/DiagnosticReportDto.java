package com.sentinal.remediation.dto;

import java.util.List;

public record DiagnosticReportDto(
        boolean advisory,
        boolean canExecute,
        String tailoredSummary,
        String probableRootCause,
        List<DiagnosticFindingDto> keyFindings,
        DependencyImpactDto dependencyImpact,
        List<RecommendedActionDto> recommendedActions,
        String safetyNotice,
        String source
) {
    public record DiagnosticFindingDto(
            String signal,
            String observation,
            String evidence
    ) {
    }

    public record DependencyImpactDto(
            List<String> upstreamDependencies,
            List<String> downstreamDependents,
            String cascadingRiskLevel,
            String blastRadiusSummary
    ) {
    }

    public record RecommendedActionDto(
            String title,
            String suggestedCommand,
            String riskLevel,
            String cascadingRiskWarning,
            boolean safeToRunDirectly,
            boolean requiresHumanConfirmation,
            List<String> preChecks
    ) {
    }
}
