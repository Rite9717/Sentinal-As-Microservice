package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.dto.RemediationVerificationResponse;
import com.sentinal.remediation.model.RemediationStatus;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class OperatorRemediationService {

    private final RemediationTaskService taskService;
    private final RemediationExecutionService executionService;
    private final RemediationDiagnosticsService diagnosticsService;

    public OperatorRemediationService(
            RemediationTaskService taskService,
            RemediationExecutionService executionService,
            RemediationDiagnosticsService diagnosticsService
    ) {
        this.taskService = taskService;
        this.executionService = executionService;
        this.diagnosticsService = diagnosticsService;
    }

    public List<RemediationTaskResponse> list(Long ownerUserId, RemediationStatus status) {
        return taskService.listOwnedTasks(ownerUserId, status);
    }

    public RemediationTaskResponse get(Long taskId, Long ownerUserId) {
        return taskService.getOwnedTask(taskId, ownerUserId);
    }

    public RemediationVerificationResponse getVerification(Long taskId, Long ownerUserId) {
        taskService.getOwnedTask(taskId, ownerUserId);
        return taskService.getVerification(taskId);
    }

    public RemediationTaskResponse approveAndExecute(
            Long taskId,
            Long ownerUserId,
            String actorId,
            String message
    ) {
        taskService.transitionOwnedTask(
                taskId,
                ownerUserId,
                RemediationStatus.APPROVED,
                actorId,
                message
        );
        return executionService.execute(taskId);
    }

    public RemediationTaskResponse reject(
            Long taskId,
            Long ownerUserId,
            String actorId,
            String message
    ) {
        return taskService.rejectOwnedTask(taskId, ownerUserId, actorId, message);
    }

    public RemediationTaskResponse cancel(
            Long taskId,
            Long ownerUserId,
            String actorId,
            String message
    ) {
        return taskService.transitionOwnedTask(
                taskId,
                ownerUserId,
                RemediationStatus.CANCELLED,
                actorId,
                message
        );
    }

    public RemediationTaskResponse diagnose(Long taskId, Long ownerUserId) {
        taskService.getOwnedTask(taskId, ownerUserId);
        return diagnosticsService.diagnose(taskId);
    }
}
