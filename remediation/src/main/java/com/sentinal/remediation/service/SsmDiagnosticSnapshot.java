package com.sentinal.remediation.service;

import java.util.List;

public record SsmDiagnosticSnapshot(
        String serviceLogs,
        String ssmStatusOutput,
        String dmesgOomOutput,
        List<String> reverseDependencies,
        List<String> forwardDependencies,
        String collectionNote
) {
    public static SsmDiagnosticSnapshot unavailable(String note) {
        return new SsmDiagnosticSnapshot(null, null, null, List.of(), List.of(), note);
    }
}
