package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.dto.RemediationVerificationResponse;
import com.sentinal.remediation.dto.ServiceHealthVerificationDto;
import com.sentinal.remediation.model.RemediationStatus;
import com.sentinal.remediation.model.SsmCommandState;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class RemediationVerificationService {

    private final RemediationTaskService taskService;
    private final InstanceRemediationContextClient contextClient;
    private final RemediationPolicyService policyService;
    private final SsmCommandStatusService commandStatusService;
    private final MonitoringVerificationClient monitoringClient;
    private final RemediationDiagnosticsService diagnosticsService;
    private final EscalationAlertService escalationAlertService;
    private final int stabilizationWindowSeconds;
    private final int verificationTimeoutSeconds;
    private final int dispatchGraceSeconds;
    private final int commandPollTimeoutSeconds;

    public RemediationVerificationService(
            RemediationTaskService taskService,
            InstanceRemediationContextClient contextClient,
            RemediationPolicyService policyService,
            SsmCommandStatusService commandStatusService,
            MonitoringVerificationClient monitoringClient,
            RemediationDiagnosticsService diagnosticsService,
            EscalationAlertService escalationAlertService,
            @Value("${sentinal.verification.stabilization-window-seconds:15}") int stabilizationWindowSeconds,
            @Value("${sentinal.verification.timeout-seconds:300}") int verificationTimeoutSeconds,
            @Value("${sentinal.verification.dispatch-grace-seconds:30}") int dispatchGraceSeconds,
            @Value("${sentinal.verification.command-poll-timeout-seconds:300}") int commandPollTimeoutSeconds
    ) {
        this.taskService = taskService;
        this.contextClient = contextClient;
        this.policyService = policyService;
        this.commandStatusService = commandStatusService;
        this.monitoringClient = monitoringClient;
        this.diagnosticsService = diagnosticsService;
        this.escalationAlertService = escalationAlertService;
        this.stabilizationWindowSeconds = stabilizationWindowSeconds;
        this.verificationTimeoutSeconds = verificationTimeoutSeconds;
        this.dispatchGraceSeconds = dispatchGraceSeconds;
        this.commandPollTimeoutSeconds = commandPollTimeoutSeconds;
    }

    public RemediationTaskResponse verify(Long taskId) {
        RemediationTaskResponse task = taskService.getTask(taskId);
        if (isTerminal(task.status()) || task.status() == RemediationStatus.FAILED) {
            return task;
        }
        if (task.status() == RemediationStatus.EXECUTING) {
            return verifyCommand(task);
        }
        if (task.status() == RemediationStatus.VERIFYING) {
            return verifyService(task);
        }
        return task;
    }

    private RemediationTaskResponse verifyCommand(RemediationTaskResponse task) {
        LocalDateTime now = LocalDateTime.now();
        if (task.awsExecutionId() == null || task.awsExecutionId().isBlank()) {
            if (task.executionStartedAt() != null
                    && now.isBefore(task.executionStartedAt().plusSeconds(dispatchGraceSeconds))) {
                return task;
            }
            return diagnoseIfEscalated(taskService.escalateCommandFailure(
                    task.id(),
                    failedResult("MissingCommandId", "Execution was claimed but no SSM command ID was persisted")
            ));
        }

        try {
            InstanceRemediationContextDto context = contextClient.getContext(task.instanceId());
            policyService.validateVerification(task, context);
            SsmCommandResult commandResult = commandStatusService.getStatus(task, context);
            if (commandResult.state() == SsmCommandState.PENDING) {
                if (commandPollingExpired(task, now)) {
                    return diagnoseIfEscalated(taskService.escalateCommandFailure(
                            task.id(),
                            failedResult("CommandPollingTimedOut", "SSM command did not reach a terminal state")
                    ));
                }
                return task;
            }
            if (commandResult.state() == SsmCommandState.FAILED) {
                return diagnoseIfEscalated(taskService.escalateCommandFailure(task.id(), commandResult));
            }
            return taskService.beginVerification(
                    task.id(),
                    commandResult,
                    stabilizationWindowSeconds,
                    verificationTimeoutSeconds
            );
        } catch (RuntimeException exception) {
            if (commandPollingExpired(task, now)) {
                return diagnoseIfEscalated(taskService.escalateCommandFailure(
                        task.id(),
                        failedResult("CommandStatusUnavailable", safeMessage(exception))
                ));
            }
            throw exception;
        }
    }

    private RemediationTaskResponse verifyService(RemediationTaskResponse task) {
        RemediationVerificationResponse verification = taskService.getVerification(task.id());
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(verification.startedAt().plusSeconds(verification.stabilizationWindowSeconds()))) {
            return task;
        }

        try {
            InstanceRemediationContextDto context = contextClient.getContext(task.instanceId());
            policyService.validateVerification(task, context);
            ServiceHealthVerificationDto observation = monitoringClient.getServiceHealth(
                    task.instanceId(),
                    task.serviceName()
            );
            return diagnoseIfEscalated(taskService.recordServiceObservation(task.id(), observation));
        } catch (RuntimeException exception) {
            if (!now.isBefore(verification.deadlineAt())) {
                return diagnoseIfEscalated(taskService.recordServiceObservation(
                        task.id(),
                        new ServiceHealthVerificationDto(
                                task.serviceName(),
                                "UNKNOWN",
                                null,
                                safeMessage(exception)
                        )
                ));
            }
            throw exception;
        }
    }

    private RemediationTaskResponse diagnoseIfEscalated(RemediationTaskResponse response) {
        if (response != null && response.status() == RemediationStatus.ESCALATED) {
            RemediationTaskResponse diagnosed = diagnosticsService.diagnoseQuietly(response.id());
            escalationAlertService.notifyEscalated(diagnosed);
            return diagnosed;
        }
        return response;
    }

    private boolean commandPollingExpired(RemediationTaskResponse task, LocalDateTime now) {
        return task.executionStartedAt() != null
                && !now.isBefore(task.executionStartedAt().plusSeconds(commandPollTimeoutSeconds));
    }

    private SsmCommandResult failedResult(String status, String error) {
        return new SsmCommandResult(SsmCommandState.FAILED, status, null, null, error);
    }

    private String safeMessage(RuntimeException exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }

    private boolean isTerminal(RemediationStatus status) {
        return status == RemediationStatus.SUCCEEDED
                || status == RemediationStatus.ESCALATED
                || status == RemediationStatus.CANCELLED;
    }
}
