package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.model.GetCommandInvocationResponse;
import software.amazon.awssdk.services.ssm.model.InvocationDoesNotExistException;
import software.amazon.awssdk.services.ssm.model.SendCommandRequest;
import software.amazon.awssdk.services.ssm.model.SendCommandResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@Slf4j
public class ReadOnlySsmDiagnosticsCollector {

    private static final Pattern SAFE_SERVICE_NAME = Pattern.compile("[a-zA-Z0-9_.@-]+");
    private static final Set<String> TERMINAL_FAILURE_STATUSES = Set.of("Failed", "TimedOut", "Cancelled", "Undeliverable", "Terminated");
    private static final String SECTION_STATUS = "===SENTINAL_STATUS===";
    private static final String SECTION_LOGS = "===SENTINAL_LOGS===";
    private static final String SECTION_REV_DEPS = "===SENTINAL_REV_DEPS===";
    private static final String SECTION_FWD_DEPS = "===SENTINAL_FWD_DEPS===";
    private static final String SECTION_OOM = "===SENTINAL_OOM===";

    private final AwsStsService awsStsService;
    private final SsmClientFactory ssmClientFactory;
    private final boolean ssmDiagnosticsEnabled;
    private final boolean executionEnabled;
    private final int pollAttempts;
    private final long pollIntervalMs;

    public ReadOnlySsmDiagnosticsCollector(
            AwsStsService awsStsService,
            SsmClientFactory ssmClientFactory,
            @Value("${sentinal.diagnostics.ssm-enabled:true}") boolean ssmDiagnosticsEnabled,
            @Value("${sentinal.execution.enabled:false}") boolean executionEnabled,
            @Value("${sentinal.diagnostics.ssm-poll-attempts:6}") int pollAttempts,
            @Value("${sentinal.diagnostics.ssm-poll-interval-ms:1000}") long pollIntervalMs
    ) {
        this.awsStsService = awsStsService;
        this.ssmClientFactory = ssmClientFactory;
        this.ssmDiagnosticsEnabled = ssmDiagnosticsEnabled;
        this.executionEnabled = executionEnabled;
        this.pollAttempts = Math.max(1, pollAttempts);
        this.pollIntervalMs = Math.max(0L, pollIntervalMs);
    }

    public SsmDiagnosticSnapshot collect(RemediationTaskResponse task, InstanceRemediationContextDto context) {
        if (!ssmDiagnosticsEnabled || !executionEnabled) {
            return SsmDiagnosticSnapshot.unavailable(
                    "Live SSM log collection is disabled in this environment; diagnosis used stored task evidence and Prometheus metrics."
            );
        }
        if (context == null
                || isBlank(context.ec2InstanceId())
                || isBlank(context.region())
                || isBlank(context.roleArn())
                || !"CONNECTED".equals(context.ssmConnectionState())) {
            return SsmDiagnosticSnapshot.unavailable(
                    "Target instance SSM context is not connected; diagnosis used stored task evidence and Prometheus metrics."
            );
        }
        if (task.serviceName() == null || !SAFE_SERVICE_NAME.matcher(task.serviceName()).matches()) {
            return SsmDiagnosticSnapshot.unavailable("Service name failed safety validation for read-only log inspection.");
        }

        String unit = task.serviceName().endsWith(".service")
                ? task.serviceName()
                : task.serviceName() + ".service";

        List<String> commands = List.of(
                "echo '" + SECTION_STATUS + "'",
                "systemctl status " + unit + " --no-pager -l 2>&1 || true",
                "echo '" + SECTION_LOGS + "'",
                "journalctl -u " + unit + " -n 120 --no-pager -o short-iso 2>&1 || true",
                "echo '" + SECTION_REV_DEPS + "'",
                "systemctl list-dependencies " + unit + " --reverse --plain --no-pager 2>&1 || true",
                "echo '" + SECTION_FWD_DEPS + "'",
                "systemctl list-dependencies " + unit + " --plain --no-pager 2>&1 || true",
                "echo '" + SECTION_OOM + "'",
                "dmesg -T 2>/dev/null | grep -iE 'oom|killed process|out of memory' | tail -n 20 || true"
        );

        try {
            var credentials = awsStsService.assumeRole(
                    context.roleArn(),
                    context.externalId(),
                    "sentinal-diagnose-" + task.id()
            );
            try (SsmClient ssmClient = ssmClientFactory.create(context.region(), credentials)) {
                SendCommandResponse response = ssmClient.sendCommand(SendCommandRequest.builder()
                        .documentName("AWS-RunShellScript")
                        .instanceIds(context.ec2InstanceId())
                        .comment("Sentinal read-only diagnostics for task " + task.id())
                        .timeoutSeconds(60)
                        .parameters(Map.of("commands", commands))
                        .build());
                String commandId = response.command() == null ? null : response.command().commandId();
                if (isBlank(commandId)) {
                    return SsmDiagnosticSnapshot.unavailable("SSM returned no command ID for read-only diagnostic collection.");
                }
                return pollCommandOutput(ssmClient, commandId, context.ec2InstanceId(), unit);
            }
        } catch (Exception exception) {
            log.warn("Read-only SSM log collection failed for task {}: {}", task.id(), exception.getMessage());
            return SsmDiagnosticSnapshot.unavailable(
                    "Live SSM log collection could not complete (" + safeMessage(exception) + "); diagnosis used available Prometheus metrics and task evidence."
            );
        }
    }

    private SsmDiagnosticSnapshot pollCommandOutput(
            SsmClient ssmClient,
            String commandId,
            String ec2InstanceId,
            String unit
    ) {
        for (int attempt = 0; attempt < pollAttempts; attempt++) {
            try {
                GetCommandInvocationResponse invocation = ssmClient.getCommandInvocation(req -> req
                        .commandId(commandId)
                        .instanceId(ec2InstanceId));
                String status = invocation.statusAsString();
                if ("Success".equals(status)) {
                    return parseOutput(invocation.standardOutputContent(), unit);
                }
                if (TERMINAL_FAILURE_STATUSES.contains(status)) {
                    return SsmDiagnosticSnapshot.unavailable(
                            "Read-only SSM diagnostic command ended with status " + status + "."
                    );
                }
            } catch (InvocationDoesNotExistException ignored) {
                // SSM invocation is not yet registered; retry briefly.
            }
            sleepBetweenPolls(attempt);
        }
        return SsmDiagnosticSnapshot.unavailable(
                "Read-only SSM diagnostic command did not finish within the collection window; diagnosis used stored evidence and Prometheus metrics."
        );
    }

    static SsmDiagnosticSnapshot parseOutput(String rawOutput, String unit) {
        if (rawOutput == null || rawOutput.isBlank()) {
            return SsmDiagnosticSnapshot.unavailable("Read-only SSM diagnostic command returned empty output.");
        }
        String statusSection = extractSection(rawOutput, SECTION_STATUS, SECTION_LOGS);
        String logsSection = extractSection(rawOutput, SECTION_LOGS, SECTION_REV_DEPS);
        String revDepsSection = extractSection(rawOutput, SECTION_REV_DEPS, SECTION_FWD_DEPS);
        String fwdDepsSection = extractSection(rawOutput, SECTION_FWD_DEPS, SECTION_OOM);
        String oomSection = extractSection(rawOutput, SECTION_OOM, null);

        return new SsmDiagnosticSnapshot(
                logsSection,
                statusSection,
                oomSection,
                parseDependencies(revDepsSection, unit),
                parseDependencies(fwdDepsSection, unit),
                "Collected live read-only systemd status, journalctl logs, and dependency graph via AWS SSM."
        );
    }

    private static String extractSection(String raw, String startMarker, String endMarker) {
        int start = raw.indexOf(startMarker);
        if (start < 0) {
            return null;
        }
        int contentStart = start + startMarker.length();
        int end = endMarker == null ? raw.length() : raw.indexOf(endMarker, contentStart);
        if (end < 0) {
            end = raw.length();
        }
        String slice = raw.substring(contentStart, end).trim();
        return slice.isEmpty() ? null : slice;
    }

    private static List<String> parseDependencies(String section, String selfUnit) {
        if (section == null || section.isBlank()) {
            return List.of();
        }
        List<String> units = new ArrayList<>();
        for (String line : section.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()
                    || trimmed.equalsIgnoreCase(selfUnit)
                    || trimmed.startsWith("●")
                    || trimmed.startsWith("○")) {
                continue;
            }
            if ((trimmed.endsWith(".service") || trimmed.endsWith(".target") || trimmed.endsWith(".socket"))
                    && !units.contains(trimmed)) {
                units.add(trimmed);
            }
        }
        return List.copyOf(units);
    }

    private void sleepBetweenPolls(int attempt) {
        if (pollIntervalMs <= 0 || attempt + 1 >= pollAttempts) {
            return;
        }
        try {
            Thread.sleep(pollIntervalMs);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }
}
