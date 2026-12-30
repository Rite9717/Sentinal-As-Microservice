package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.exception.InvalidRemediationTransitionException;
import com.sentinal.remediation.exception.RemediationExecutionException;
import com.sentinal.remediation.exception.RemediationPolicyViolationException;
import com.sentinal.remediation.model.RemediationStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class RemediationExecutionService {

    private final RemediationTaskService taskService;
    private final InstanceRemediationContextClient contextClient;
    private final RemediationPolicyService policyService;
    private final RemediationRunbookExecutor runbookExecutor;
    private final RemediationDiagnosticsService diagnosticsService;
    private final EscalationAlertService escalationAlertService;
    private final boolean executionEnabled;

    public RemediationExecutionService(
            RemediationTaskService taskService,
            InstanceRemediationContextClient contextClient,
            RemediationPolicyService policyService,
            RemediationRunbookExecutor runbookExecutor,
            boolean executionEnabled
    ) {
        this(taskService, contextClient, policyService, runbookExecutor, null, null, executionEnabled);
    }

    @Autowired
    public RemediationExecutionService(
            RemediationTaskService taskService,
            InstanceRemediationContextClient contextClient,
            RemediationPolicyService policyService,
            RemediationRunbookExecutor runbookExecutor,
            RemediationDiagnosticsService diagnosticsService,
            EscalationAlertService escalationAlertService,
            @Value("${sentinal.execution.enabled:false}") boolean executionEnabled
    ) {
        this.taskService = taskService;
        this.contextClient = contextClient;
        this.policyService = policyService;
        this.runbookExecutor = runbookExecutor;
        this.diagnosticsService = diagnosticsService;
        this.escalationAlertService = escalationAlertService;
        this.executionEnabled = executionEnabled;
    }

    public RemediationTaskResponse execute(Long taskId) {
        if (!executionEnabled) {
            throw new RemediationPolicyViolationException(
                    "AWS remediation execution is disabled for this deployment"
            );
        }
        RemediationTaskResponse task = taskService.getTask(taskId);
        if (task.status() != RemediationStatus.APPROVED) {
            throw new InvalidRemediationTransitionException(task.status(), RemediationStatus.EXECUTING);
        }

        InstanceRemediationContextDto context = contextClient.getContext(task.instanceId());
        policyService.validateExecution(task, context);
        RemediationTaskResponse claimedTask = taskService.beginExecution(taskId);

        final String commandId;
        try {
            commandId = runbookExecutor.execute(claimedTask, context);
        } catch (RuntimeException exception) {
            String message = safeFailureMessage(exception);
            taskService.failExecution(taskId, message);
            RemediationTaskResponse diagnosed = diagnosticsService != null
                    ? diagnosticsService.diagnoseQuietly(taskId)
                    : taskService.getTask(taskId);
            if (escalationAlertService != null) {
                escalationAlertService.notifyEscalated(diagnosed);
            }
            throw new RemediationExecutionException(message, exception);
        }
        return taskService.recordAwsExecution(taskId, commandId);
    }

    private String safeFailureMessage(RuntimeException exception) {
        String detail = exception.getMessage();
        if (detail == null || detail.isBlank()) {
            detail = exception.getClass().getSimpleName();
        }
        String message = "AWS Systems Manager command dispatch failed: " + detail;
        return message.substring(0, Math.min(message.length(), 2000));
    }
}
