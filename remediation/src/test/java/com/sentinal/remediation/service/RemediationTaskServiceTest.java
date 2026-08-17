package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.CreateRemediationTaskRequest;
import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.dto.TransitionRemediationTaskRequest;
import com.sentinal.remediation.exception.DuplicateRemediationEventException;
import com.sentinal.remediation.exception.InvalidRemediationTransitionException;
import com.sentinal.remediation.model.RemediationActorType;
import com.sentinal.remediation.model.RemediationEventType;
import com.sentinal.remediation.model.RemediationRisk;
import com.sentinal.remediation.model.RemediationStatus;
import com.sentinal.remediation.model.RunbookKey;
import com.sentinal.remediation.repository.RemediationStepRepository;
import com.sentinal.remediation.repository.RemediationTaskRepository;
import com.sentinal.remediation.repository.RemediationVerificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class RemediationTaskServiceTest {

    @Autowired
    private RemediationTaskService taskService;

    @Autowired
    private RemediationStepRepository stepRepository;

    @Autowired
    private RemediationTaskRepository taskRepository;

    @Autowired
    private RemediationVerificationRepository verificationRepository;

    @BeforeEach
    void cleanDatabase() {
        verificationRepository.deleteAll();
        stepRepository.deleteAll();
        taskRepository.deleteAll();
    }

    @Test
    void createsPlannedTaskWaitingForApprovalWithCompleteAuditTrail() {
        RemediationTaskResponse response = createTask("event-1");

        assertThat(response.status()).isEqualTo(RemediationStatus.WAITING_APPROVAL);
        assertThat(response.ownerUserId()).isEqualTo(99L);
        assertThat(response.runbookKey()).isEqualTo(RunbookKey.RESTART_SYSTEMD_SERVICE);
        assertThat(response.runbookVersion()).isEqualTo("1");
        assertThat(response.risk()).isEqualTo(RemediationRisk.MEDIUM);
        assertThat(response.approvalRequired()).isTrue();
        assertThat(response.steps()).hasSize(3);
        assertThat(response.steps().getFirst().fromStatus()).isNull();
        assertThat(response.steps().getFirst().toStatus()).isEqualTo(RemediationStatus.RECEIVED);
        assertThat(response.steps().get(1).toStatus()).isEqualTo(RemediationStatus.PLANNED);
        assertThat(response.steps().getLast().toStatus()).isEqualTo(RemediationStatus.WAITING_APPROVAL);
    }

    @Test
    void rejectsDuplicateEventKey() {
        createTask("event-duplicate");

        assertThatThrownBy(() -> createTask("event-duplicate"))
                .isInstanceOf(DuplicateRemediationEventException.class);
    }

    @Test
    void resolvesTaskByEventKeyAfterDuplicateDelivery() {
        RemediationTaskResponse created = createTask("event-resolve");

        RemediationTaskResponse resolved = taskService.getTaskByEventKey("event-resolve");

        assertThat(resolved.id()).isEqualTo(created.id());
        assertThat(resolved.eventKey()).isEqualTo("event-resolve");
    }

    @Test
    void appliesValidTransitionAndRecordsAuditStep() {
        RemediationTaskResponse created = createTask("event-transition");

        RemediationTaskResponse transitioned = taskService.transitionTask(
                created.id(),
                new TransitionRemediationTaskRequest(
                        RemediationStatus.APPROVED,
                        "Operator approved the deterministic plan",
                        RemediationActorType.USER,
                        "operator-99"
                )
        );

        assertThat(transitioned.status()).isEqualTo(RemediationStatus.APPROVED);
        assertThat(transitioned.steps()).hasSize(4);
        assertThat(transitioned.steps().getLast().fromStatus()).isEqualTo(RemediationStatus.WAITING_APPROVAL);
        assertThat(transitioned.steps().getLast().toStatus()).isEqualTo(RemediationStatus.APPROVED);
    }

    @Test
    void rejectsInvalidTransition() {
        RemediationTaskResponse created = createTask("event-invalid");

        assertThatThrownBy(() -> taskService.transitionTask(
                created.id(),
                new TransitionRemediationTaskRequest(
                        RemediationStatus.EXECUTING,
                        "Attempted to bypass planning and approval",
                        RemediationActorType.SYSTEM,
                        "test"
                )
        )).isInstanceOf(InvalidRemediationTransitionException.class);
    }

    private CreateRemediationTaskRequest request(String eventKey) {
        return new CreateRemediationTaskRequest(
                eventKey,
                1L,
                10L,
                "nginx",
                RemediationEventType.SERVICE_UNHEALTHY,
                "nginx failed three consecutive health checks"
        );
    }

    private RemediationTaskResponse createTask(String eventKey) {
        return taskService.createPlannedTask(
                request(eventKey),
                context(),
                new RemediationPlan(
                        RunbookKey.RESTART_SYSTEMD_SERVICE,
                        "1",
                        RemediationRisk.MEDIUM,
                        true,
                        "Approved deterministic service restart runbook"
                )
        );
    }

    private InstanceRemediationContextDto context() {
        return new InstanceRemediationContextDto(
                1L,
                "i-1234567890abcdef0",
                99L,
                "123456789012",
                "us-east-1",
                "arn:aws:iam::123456789012:role/SentinalRemediationRole",
                "external-id",
                "UP",
                "READY_FOR_MONITORING",
                "http://prometheus:9090",
                "CONNECTED",
                null,
                true,
                "MANUAL_APPROVAL",
                java.util.List.of("nginx"),
                true,
                java.util.List.of()
        );
    }
}
