package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.CreateRemediationTaskRequest;
import com.sentinal.remediation.dto.RemediationStepResponse;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.dto.RemediationVerificationResponse;
import com.sentinal.remediation.dto.ServiceHealthVerificationDto;
import com.sentinal.remediation.dto.TransitionRemediationTaskRequest;
import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.exception.DuplicateRemediationEventException;
import com.sentinal.remediation.exception.InvalidRemediationTransitionException;
import com.sentinal.remediation.exception.RemediationTaskNotFoundException;
import com.sentinal.remediation.model.RemediationActorType;
import com.sentinal.remediation.model.RemediationStatus;
import com.sentinal.remediation.model.RemediationStep;
import com.sentinal.remediation.model.RemediationTask;
import com.sentinal.remediation.model.RemediationVerification;
import com.sentinal.remediation.observability.RemediationMetrics;
import com.sentinal.remediation.repository.RemediationStepRepository;
import com.sentinal.remediation.repository.RemediationTaskRepository;
import com.sentinal.remediation.repository.RemediationVerificationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class RemediationTaskService {

    private static final Set<RemediationStatus> TERMINAL_STATUSES = Set.of(
            RemediationStatus.SUCCEEDED,
            RemediationStatus.ESCALATED,
            RemediationStatus.CANCELLED
    );

    private static final Map<RemediationStatus, Set<RemediationStatus>> ALLOWED_TRANSITIONS = allowedTransitions();

    private final RemediationTaskRepository taskRepository;
    private final RemediationStepRepository stepRepository;
    private final RemediationVerificationRepository verificationRepository;
    private final RemediationMetrics remediationMetrics;

    public RemediationTaskService(
            RemediationTaskRepository taskRepository,
            RemediationStepRepository stepRepository,
            RemediationVerificationRepository verificationRepository,
            RemediationMetrics remediationMetrics
    ) {
        this.taskRepository = taskRepository;
        this.stepRepository = stepRepository;
        this.verificationRepository = verificationRepository;
        this.remediationMetrics = remediationMetrics;
    }

    @Transactional
    public RemediationTaskResponse createPlannedTask(
            CreateRemediationTaskRequest request,
            InstanceRemediationContextDto context,
            RemediationPlan plan
    ) {
        if (taskRepository.findByEventKey(request.eventKey()).isPresent()) {
            throw new DuplicateRemediationEventException(request.eventKey());
        }

        LocalDateTime now = LocalDateTime.now();
        RemediationTask task = new RemediationTask();
        task.setEventKey(request.eventKey());
        task.setInstanceId(request.instanceId());
        task.setIncidentId(request.incidentId());
        task.setOwnerUserId(context.ownerUserId());
        task.setServiceName(request.serviceName());
        task.setEventType(request.eventType());
        task.setRunbookKey(plan.runbookKey());
        task.setRunbookVersion(plan.runbookVersion());
        task.setRisk(plan.risk());
        task.setApprovalRequired(plan.approvalRequired());
        task.setPlanningReason(plan.reason());
        task.setStatus(RemediationStatus.RECEIVED);
        task.setTriggerReason(request.triggerReason());
        task.setRequestedAt(now);
        task.setUpdatedAt(now);

        try {
            task = taskRepository.saveAndFlush(task);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateRemediationEventException(request.eventKey());
        }

        saveStep(
                task,
                null,
                RemediationStatus.RECEIVED,
                RemediationActorType.SYSTEM,
                "remediation-service",
                "Remediation event accepted"
        );

        task.setStatus(RemediationStatus.PLANNED);
        task.setUpdatedAt(LocalDateTime.now());
        taskRepository.save(task);
        saveStep(
                task,
                RemediationStatus.RECEIVED,
                RemediationStatus.PLANNED,
                RemediationActorType.SYSTEM,
                "deterministic-planner",
                plan.reason()
        );

        RemediationStatus plannedTarget = plan.approvalRequired()
                ? RemediationStatus.WAITING_APPROVAL
                : RemediationStatus.APPROVED;
        task.setStatus(plannedTarget);
        task.setUpdatedAt(LocalDateTime.now());
        if (plannedTarget == RemediationStatus.APPROVED) {
            task.setApprovedAt(task.getUpdatedAt());
        }
        taskRepository.save(task);
        saveStep(
                task,
                RemediationStatus.PLANNED,
                plannedTarget,
                RemediationActorType.SYSTEM,
                "remediation-policy",
                plan.approvalRequired()
                        ? "Manual approval is required before execution"
                        : "Policy approved execution"
        );
        return toResponse(task);
    }

    @Transactional
    public RemediationTaskResponse transitionTask(Long taskId, TransitionRemediationTaskRequest request) {
        RemediationTask task = taskRepository.findByIdForUpdate(taskId)
                .orElseThrow(() -> new RemediationTaskNotFoundException(taskId));

        RemediationStatus current = task.getStatus();
        RemediationStatus target = request.targetStatus();
        if (target != RemediationStatus.APPROVED && target != RemediationStatus.CANCELLED) {
            throw new InvalidRemediationTransitionException(current, target);
        }
        if (target == RemediationStatus.APPROVED
                && (request.actorType() != RemediationActorType.USER
                || request.actorId() == null
                || request.actorId().isBlank())) {
            throw new IllegalArgumentException("Approval requires an authenticated user actor");
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(current, Set.of()).contains(target)) {
            throw new InvalidRemediationTransitionException(current, target);
        }

        LocalDateTime now = LocalDateTime.now();
        task.setStatus(target);
        task.setUpdatedAt(now);
        if (target == RemediationStatus.APPROVED) {
            task.setApprovedAt(now);
        }
        if (target == RemediationStatus.EXECUTING) {
            task.setExecutionStartedAt(now);
        }
        if (target == RemediationStatus.FAILED) {
            task.setFailureReason(request.message());
        }
        if (TERMINAL_STATUSES.contains(target)) {
            task.setCompletedAt(now);
        }

        taskRepository.save(task);
        saveStep(
                task,
                current,
                target,
                request.actorType() == null ? RemediationActorType.SYSTEM : request.actorType(),
                request.actorId(),
                request.message()
        );
        return toResponse(task);
    }

    @Transactional
    public RemediationTaskResponse transitionOwnedTask(
            Long taskId,
            Long ownerUserId,
            RemediationStatus targetStatus,
            String actorId,
            String message
    ) {
        RemediationTask task = taskRepository.findByIdForUpdate(taskId)
                .filter(candidate -> candidate.getOwnerUserId().equals(ownerUserId))
                .orElseThrow(() -> new RemediationTaskNotFoundException(taskId));

        if (targetStatus != RemediationStatus.APPROVED && targetStatus != RemediationStatus.CANCELLED) {
            throw new InvalidRemediationTransitionException(task.getStatus(), targetStatus);
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(task.getStatus(), Set.of()).contains(targetStatus)) {
            throw new InvalidRemediationTransitionException(task.getStatus(), targetStatus);
        }

        LocalDateTime now = LocalDateTime.now();
        RemediationStatus previousStatus = task.getStatus();
        task.setStatus(targetStatus);
        task.setUpdatedAt(now);
        if (targetStatus == RemediationStatus.APPROVED) {
            task.setApprovedAt(now);
        }
        if (targetStatus == RemediationStatus.CANCELLED) {
            task.setCompletedAt(now);
        }
        taskRepository.save(task);
        saveStep(
                task,
                previousStatus,
                targetStatus,
                RemediationActorType.USER,
                actorId,
                message
        );
        return toResponse(task);
    }

    @Transactional
    public RemediationTaskResponse beginExecution(Long taskId) {
        RemediationTask task = taskRepository.findByIdForUpdate(taskId)
                .orElseThrow(() -> new RemediationTaskNotFoundException(taskId));
        if (task.getStatus() != RemediationStatus.APPROVED) {
            throw new InvalidRemediationTransitionException(task.getStatus(), RemediationStatus.EXECUTING);
        }

        LocalDateTime now = LocalDateTime.now();
        task.setStatus(RemediationStatus.EXECUTING);
        task.setExecutionStartedAt(now);
        task.setUpdatedAt(now);
        taskRepository.save(task);
        saveStep(
                task,
                RemediationStatus.APPROVED,
                RemediationStatus.EXECUTING,
                RemediationActorType.SYSTEM,
                "ssm-runbook-executor",
                "Execution claimed; preparing AWS Systems Manager command"
        );
        return toResponse(task);
    }

    @Transactional
    public RemediationTaskResponse recordAwsExecution(Long taskId, String awsExecutionId) {
        RemediationTask task = taskRepository.findByIdForUpdate(taskId)
                .orElseThrow(() -> new RemediationTaskNotFoundException(taskId));
        if (task.getStatus() != RemediationStatus.EXECUTING) {
            throw new InvalidRemediationTransitionException(task.getStatus(), RemediationStatus.EXECUTING);
        }
        if (awsExecutionId == null || awsExecutionId.isBlank()) {
            throw new IllegalArgumentException("AWS execution ID must not be blank");
        }
        if (task.getAwsExecutionId() != null) {
            throw new IllegalStateException("An AWS execution is already attached to remediation task " + taskId);
        }

        task.setAwsExecutionId(awsExecutionId);
        task.setUpdatedAt(LocalDateTime.now());
        taskRepository.save(task);
        saveStep(
                task,
                RemediationStatus.EXECUTING,
                RemediationStatus.EXECUTING,
                RemediationActorType.SYSTEM,
                "aws-ssm",
                "AWS Systems Manager accepted command " + awsExecutionId
        );
        return toResponse(task);
    }

    @Transactional
    public void failExecution(Long taskId, String failureReason) {
        RemediationTask task = taskRepository.findByIdForUpdate(taskId)
                .orElseThrow(() -> new RemediationTaskNotFoundException(taskId));
        if (task.getStatus() != RemediationStatus.EXECUTING) {
            return;
        }
        String safeReason = failureReason == null || failureReason.isBlank()
                ? "AWS Systems Manager command dispatch failed"
                : failureReason.substring(0, Math.min(failureReason.length(), 2000));
        task.setStatus(RemediationStatus.FAILED);
        task.setFailureReason(safeReason);
        task.setUpdatedAt(LocalDateTime.now());
        taskRepository.save(task);
        saveStep(
                task,
                RemediationStatus.EXECUTING,
                RemediationStatus.FAILED,
                RemediationActorType.SYSTEM,
                "ssm-runbook-executor",
                safeReason
        );
    }

    @Transactional
    public RemediationTaskResponse beginVerification(
            Long taskId,
            SsmCommandResult commandResult,
            int stabilizationWindowSeconds,
            int timeoutSeconds
    ) {
        RemediationTask task = taskRepository.findByIdForUpdate(taskId)
                .orElseThrow(() -> new RemediationTaskNotFoundException(taskId));
        if (task.getStatus() == RemediationStatus.VERIFYING) {
            return toResponse(task);
        }
        if (task.getStatus() != RemediationStatus.EXECUTING) {
            throw new InvalidRemediationTransitionException(task.getStatus(), RemediationStatus.VERIFYING);
        }
        if (verificationRepository.findByTask_Id(taskId).isPresent()) {
            throw new IllegalStateException("Verification already exists for remediation task " + taskId);
        }

        LocalDateTime now = LocalDateTime.now();
        RemediationVerification verification = new RemediationVerification();
        verification.setTask(task);
        verification.setExpectedServiceStatus("HEALTHY");
        verification.setObservedServiceStatus("PENDING");
        verification.setCommandStatus(commandResult.status());
        verification.setCommandResponseCode(commandResult.responseCode());
        verification.setStabilizationWindowSeconds(stabilizationWindowSeconds);
        verification.setBeforeEvidence(task.getTriggerReason());
        verification.setAfterEvidence(commandEvidence(commandResult));
        verification.setPassed(null);
        verification.setAttemptCount(0);
        verification.setStartedAt(now);
        verification.setDeadlineAt(now.plusSeconds(timeoutSeconds));
        verification.setLastCheckedAt(now);
        verificationRepository.save(verification);

        task.setStatus(RemediationStatus.VERIFYING);
        task.setUpdatedAt(now);
        taskRepository.save(task);
        saveStep(
                task,
                RemediationStatus.EXECUTING,
                RemediationStatus.VERIFYING,
                RemediationActorType.SYSTEM,
                "remediation-verifier",
                "SSM command succeeded; waiting for service stabilization"
        );
        return toResponse(task);
    }

    @Transactional
    public RemediationTaskResponse escalateCommandFailure(Long taskId, SsmCommandResult commandResult) {
        RemediationTask task = taskRepository.findByIdForUpdate(taskId)
                .orElseThrow(() -> new RemediationTaskNotFoundException(taskId));
        if (task.getStatus() == RemediationStatus.ESCALATED) {
            return toResponse(task);
        }
        if (task.getStatus() != RemediationStatus.EXECUTING) {
            throw new InvalidRemediationTransitionException(task.getStatus(), RemediationStatus.FAILED);
        }

        LocalDateTime now = LocalDateTime.now();
        String reason = limited("SSM command ended with status " + commandResult.status()
                + "; stderr=" + safeText(commandResult.standardError()), 2000);
        RemediationVerification verification = verificationRepository.findByTask_Id(taskId)
                .orElseGet(RemediationVerification::new);
        verification.setTask(task);
        verification.setExpectedServiceStatus("HEALTHY");
        verification.setObservedServiceStatus("NOT_CHECKED");
        verification.setCommandStatus(commandResult.status());
        verification.setCommandResponseCode(commandResult.responseCode());
        verification.setStabilizationWindowSeconds(0);
        verification.setBeforeEvidence(task.getTriggerReason());
        verification.setAfterEvidence(commandEvidence(commandResult));
        verification.setPassed(false);
        verification.setFailureReason(reason);
        verification.setAttemptCount(0);
        verification.setStartedAt(now);
        verification.setDeadlineAt(now);
        verification.setLastCheckedAt(now);
        verification.setVerifiedAt(now);
        verificationRepository.save(verification);

        task.setStatus(RemediationStatus.FAILED);
        task.setFailureReason(reason);
        task.setUpdatedAt(now);
        taskRepository.save(task);
        saveStep(task, RemediationStatus.EXECUTING, RemediationStatus.FAILED,
                RemediationActorType.SYSTEM, "remediation-verifier", reason);

        task.setStatus(RemediationStatus.ESCALATED);
        task.setCompletedAt(now);
        task.setUpdatedAt(now);
        taskRepository.save(task);
        saveStep(task, RemediationStatus.FAILED, RemediationStatus.ESCALATED,
                RemediationActorType.SYSTEM, "remediation-verifier",
                "SSM execution failed; operator intervention required");
        return toResponse(task);
    }

    @Transactional
    public RemediationTaskResponse recordServiceObservation(
            Long taskId,
            ServiceHealthVerificationDto observation
    ) {
        RemediationTask task = taskRepository.findByIdForUpdate(taskId)
                .orElseThrow(() -> new RemediationTaskNotFoundException(taskId));
        if (task.getStatus() == RemediationStatus.SUCCEEDED
                || task.getStatus() == RemediationStatus.ESCALATED) {
            return toResponse(task);
        }
        if (task.getStatus() != RemediationStatus.VERIFYING) {
            throw new InvalidRemediationTransitionException(task.getStatus(), RemediationStatus.VERIFYING);
        }
        RemediationVerification verification = verificationRepository.findByTaskIdForUpdate(taskId)
                .orElseThrow(() -> new IllegalStateException("Verification record is missing for task " + taskId));

        LocalDateTime now = LocalDateTime.now();
        String observedStatus = observation.status() == null ? "UNKNOWN" : observation.status();
        verification.setObservedServiceStatus(observedStatus);
        verification.setAttemptCount(verification.getAttemptCount() + 1);
        verification.setLastCheckedAt(now);
        verification.setAfterEvidence(appendEvidence(
                verification.getAfterEvidence(),
                "service=" + observation.serviceName()
                        + " status=" + observedStatus
                        + " activeValue=" + observation.activeValue()
                        + " error=" + safeText(observation.errorMessage())
        ));

        if ("HEALTHY".equals(observedStatus)) {
            verification.setPassed(true);
            verification.setFailureReason(null);
            verification.setVerifiedAt(now);
            verificationRepository.save(verification);
            task.setStatus(RemediationStatus.SUCCEEDED);
            task.setFailureReason(null);
            task.setCompletedAt(now);
            task.setUpdatedAt(now);
            taskRepository.save(task);
            saveStep(task, RemediationStatus.VERIFYING, RemediationStatus.SUCCEEDED,
                    RemediationActorType.SYSTEM, "remediation-verifier",
                    "Service remained healthy after remediation");
            return toResponse(task);
        }

        if (!now.isBefore(verification.getDeadlineAt())) {
            String reason = limited(
                    "Service did not become healthy before verification deadline; last status=" + observedStatus,
                    2000
            );
            verification.setPassed(false);
            verification.setFailureReason(reason);
            verification.setVerifiedAt(now);
            verificationRepository.save(verification);
            task.setStatus(RemediationStatus.ESCALATED);
            task.setFailureReason(reason);
            task.setCompletedAt(now);
            task.setUpdatedAt(now);
            taskRepository.save(task);
            saveStep(task, RemediationStatus.VERIFYING, RemediationStatus.ESCALATED,
                    RemediationActorType.SYSTEM, "remediation-verifier", reason);
            return toResponse(task);
        }

        verificationRepository.save(verification);
        return toResponse(task);
    }

    @Transactional(readOnly = true)
    public RemediationVerificationResponse getVerification(Long taskId) {
        RemediationVerification verification = verificationRepository.findByTask_Id(taskId)
                .orElseThrow(() -> new RemediationTaskNotFoundException(taskId));
        return toVerificationResponse(verification);
    }

    @Transactional(readOnly = true)
    public List<Long> getVerificationCandidateIds() {
        return taskRepository.findTop100ByStatusInOrderByUpdatedAtAsc(
                        Set.of(RemediationStatus.EXECUTING, RemediationStatus.VERIFYING)
                ).stream()
                .map(RemediationTask::getId)
                .toList();
    }

    @Transactional(readOnly = true)
    public RemediationTaskResponse getTask(Long taskId) {
        RemediationTask task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RemediationTaskNotFoundException(taskId));
        return toResponse(task);
    }

    @Transactional(readOnly = true)
    public RemediationTaskResponse getOwnedTask(Long taskId, Long ownerUserId) {
        RemediationTask task = taskRepository.findById(taskId)
                .filter(candidate -> candidate.getOwnerUserId().equals(ownerUserId))
                .orElseThrow(() -> new RemediationTaskNotFoundException(taskId));
        return toResponse(task);
    }

    @Transactional(readOnly = true)
    public List<RemediationTaskResponse> listOwnedTasks(Long ownerUserId, RemediationStatus status) {
        List<RemediationTask> tasks = status == null
                ? taskRepository.findTop100ByOwnerUserIdOrderByUpdatedAtDesc(ownerUserId)
                : taskRepository.findTop100ByOwnerUserIdAndStatusOrderByUpdatedAtDesc(ownerUserId, status);
        return tasks.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public RemediationTaskResponse getTaskByEventKey(String eventKey) {
        RemediationTask task = taskRepository.findByEventKey(eventKey)
                .orElseThrow(() -> new RemediationTaskNotFoundException(eventKey));
        return toResponse(task);
    }

    private void saveStep(
            RemediationTask task,
            RemediationStatus fromStatus,
            RemediationStatus toStatus,
            RemediationActorType actorType,
            String actorId,
            String message
    ) {
        RemediationStep step = new RemediationStep();
        step.setTask(task);
        step.setFromStatus(fromStatus);
        step.setToStatus(toStatus);
        step.setActorType(actorType);
        step.setActorId(actorId);
        step.setMessage(message);
        step.setCreatedAt(LocalDateTime.now());
        stepRepository.save(step);
        remediationMetrics.recordTransition(fromStatus, toStatus);
    }

    private RemediationVerificationResponse toVerificationResponse(RemediationVerification verification) {
        return new RemediationVerificationResponse(
                verification.getId(),
                verification.getTask().getId(),
                verification.getExpectedServiceStatus(),
                verification.getObservedServiceStatus(),
                verification.getCommandStatus(),
                verification.getCommandResponseCode(),
                verification.getStabilizationWindowSeconds(),
                verification.getBeforeEvidence(),
                verification.getAfterEvidence(),
                verification.getPassed(),
                verification.getFailureReason(),
                verification.getAttemptCount(),
                verification.getStartedAt(),
                verification.getDeadlineAt(),
                verification.getLastCheckedAt(),
                verification.getVerifiedAt()
        );
    }

    private String commandEvidence(SsmCommandResult result) {
        return limited(
                "ssmStatus=" + result.status()
                        + " responseCode=" + result.responseCode()
                        + " stdout=" + safeText(result.standardOutput())
                        + " stderr=" + safeText(result.standardError()),
                8000
        );
    }

    private String appendEvidence(String existing, String evidence) {
        String combined = existing == null || existing.isBlank()
                ? evidence
                : existing + System.lineSeparator() + evidence;
        return limited(combined, 8000);
    }

    private String safeText(String value) {
        return value == null || value.isBlank() ? "none" : value.replaceAll("[\\r\\n]+", " ");
    }

    private String limited(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private RemediationTaskResponse toResponse(RemediationTask task) {
        List<RemediationStepResponse> steps = stepRepository.findByTaskIdOrderByCreatedAtAscIdAsc(task.getId())
                .stream()
                .map(step -> new RemediationStepResponse(
                        step.getId(),
                        step.getFromStatus(),
                        step.getToStatus(),
                        step.getActorType(),
                        step.getActorId(),
                        step.getMessage(),
                        step.getCreatedAt()
                ))
                .toList();

        return new RemediationTaskResponse(
                task.getId(),
                task.getEventKey(),
                task.getInstanceId(),
                task.getIncidentId(),
                task.getOwnerUserId(),
                task.getServiceName(),
                task.getEventType(),
                task.getRunbookKey(),
                task.getRisk(),
                task.getStatus(),
                task.getTriggerReason(),
                task.getRunbookVersion(),
                task.isApprovalRequired(),
                task.getPlanningReason(),
                task.getAwsExecutionId(),
                task.getFailureReason(),
                task.getRequestedAt(),
                task.getUpdatedAt(),
                task.getApprovedAt(),
                task.getExecutionStartedAt(),
                task.getCompletedAt(),
                steps
        );
    }

    private static Map<RemediationStatus, Set<RemediationStatus>> allowedTransitions() {
        Map<RemediationStatus, Set<RemediationStatus>> transitions = new EnumMap<>(RemediationStatus.class);
        transitions.put(RemediationStatus.RECEIVED, Set.of(RemediationStatus.PLANNED, RemediationStatus.CANCELLED));
        transitions.put(RemediationStatus.PLANNED, Set.of(
                RemediationStatus.WAITING_APPROVAL,
                RemediationStatus.APPROVED,
                RemediationStatus.FAILED,
                RemediationStatus.CANCELLED
        ));
        transitions.put(RemediationStatus.WAITING_APPROVAL, Set.of(
                RemediationStatus.APPROVED,
                RemediationStatus.CANCELLED
        ));
        transitions.put(RemediationStatus.APPROVED, Set.of(
                RemediationStatus.EXECUTING,
                RemediationStatus.CANCELLED
        ));
        transitions.put(RemediationStatus.EXECUTING, Set.of(
                RemediationStatus.VERIFYING,
                RemediationStatus.FAILED
        ));
        transitions.put(RemediationStatus.VERIFYING, Set.of(
                RemediationStatus.SUCCEEDED,
                RemediationStatus.FAILED,
                RemediationStatus.ESCALATED
        ));
        transitions.put(RemediationStatus.FAILED, Set.of(RemediationStatus.ESCALATED));
        return Map.copyOf(transitions);
    }
}
