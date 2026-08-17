package com.sentinal.remediation.controller;

import com.sentinal.remediation.dto.CreateRemediationTaskRequest;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.dto.RemediationVerificationResponse;
import com.sentinal.remediation.dto.TransitionRemediationTaskRequest;
import com.sentinal.remediation.service.RemediationTaskService;
import com.sentinal.remediation.service.RemediationOrchestrationService;
import com.sentinal.remediation.service.RemediationExecutionService;
import com.sentinal.remediation.service.RemediationVerificationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/remediations/internal/tasks")
public class InternalRemediationController {

    private final RemediationTaskService taskService;
    private final RemediationOrchestrationService orchestrationService;
    private final RemediationExecutionService executionService;
    private final RemediationVerificationService verificationService;

    public InternalRemediationController(
            RemediationTaskService taskService,
            RemediationOrchestrationService orchestrationService,
            RemediationExecutionService executionService,
            RemediationVerificationService verificationService
    ) {
        this.taskService = taskService;
        this.orchestrationService = orchestrationService;
        this.executionService = executionService;
        this.verificationService = verificationService;
    }

    @PostMapping
    public ResponseEntity<RemediationTaskResponse> createTask(
            @Valid @RequestBody CreateRemediationTaskRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orchestrationService.createAndPlan(request));
    }

    @GetMapping("/{taskId}")
    public RemediationTaskResponse getTask(@PathVariable Long taskId) {
        return taskService.getTask(taskId);
    }

    @PostMapping("/{taskId}/execute")
    public RemediationTaskResponse executeTask(@PathVariable Long taskId) {
        return executionService.execute(taskId);
    }

    @PostMapping("/{taskId}/verify")
    public RemediationTaskResponse verifyTask(@PathVariable Long taskId) {
        return verificationService.verify(taskId);
    }

    @GetMapping("/{taskId}/verification")
    public RemediationVerificationResponse getVerification(@PathVariable Long taskId) {
        return taskService.getVerification(taskId);
    }

    @GetMapping("/by-event-key")
    public RemediationTaskResponse getTaskByEventKey(@RequestParam String eventKey) {
        return taskService.getTaskByEventKey(eventKey);
    }

    @PostMapping("/{taskId}/transition")
    public RemediationTaskResponse transitionTask(
            @PathVariable Long taskId,
            @Valid @RequestBody TransitionRemediationTaskRequest request
    ) {
        return taskService.transitionTask(taskId, request);
    }
}
