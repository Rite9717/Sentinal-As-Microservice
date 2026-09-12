package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.CreateRemediationTaskRequest;
import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.dto.TransitionRemediationTaskRequest;
import com.sentinal.remediation.exception.InvalidRemediationTransitionException;
import com.sentinal.remediation.exception.RemediationExecutionException;
import com.sentinal.remediation.exception.RemediationPolicyViolationException;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SpringBootTest
class RemediationExecutionServiceTest {

    @Autowired
    private RemediationExecutionService executionService;

    @Autowired
    private RemediationTaskService taskService;

    @Autowired
    private RemediationStepRepository stepRepository;

    @Autowired
    private RemediationTaskRepository taskRepository;

    @Autowired
    private RemediationVerificationRepository verificationRepository;

    @MockitoBean
    private InstanceRemediationContextClient contextClient;

    @MockitoBean
    private RemediationRunbookExecutor runbookExecutor;

    @BeforeEach
    void cleanDatabase() {
        verificationRepository.deleteAll();
        stepRepository.deleteAll();
        taskRepository.deleteAll();
    }

    @Test
    void dispatchesApprovedTaskAndPersistsSsmCommandId() {
        RemediationTaskResponse approved = approvedTask("execute-success");
        InstanceRemediationContextDto context = context();
        when(contextClient.getContext(1L)).thenReturn(context);
        when(runbookExecutor.execute(any(RemediationTaskResponse.class), eq(context)))
                .thenReturn("command-123");

        RemediationTaskResponse executed = executionService.execute(approved.id());

        assertThat(executed.status()).isEqualTo(RemediationStatus.EXECUTING);
        assertThat(executed.awsExecutionId()).isEqualTo("command-123");
        assertThat(executed.executionStartedAt()).isNotNull();
        assertThat(executed.steps()).hasSize(6);
        assertThat(executed.steps().getLast().message()).contains("command-123");
    }

    @Test
    void escalatesTaskWhenSsmDispatchFails() {
        RemediationTaskResponse approved = approvedTask("execute-failure");
        InstanceRemediationContextDto context = context();
        when(contextClient.getContext(1L)).thenReturn(context);
        when(runbookExecutor.execute(any(RemediationTaskResponse.class), eq(context)))
                .thenThrow(new IllegalStateException("SSM unavailable"));

        assertThatThrownBy(() -> executionService.execute(approved.id()))
                .isInstanceOf(RemediationExecutionException.class)
                .hasMessageContaining("SSM unavailable");

        RemediationTaskResponse escalated = taskService.getTask(approved.id());
        assertThat(escalated.status()).isEqualTo(RemediationStatus.ESCALATED);
        assertThat(escalated.failureReason()).contains("SSM unavailable");
        assertThat(escalated.completedAt()).isNotNull();
        assertThat(escalated.awsExecutionId()).isNull();
    }

    @Test
    void rejectsExecutionBeforeApprovalWithoutCallingAws() {
        RemediationTaskResponse waiting = createTask("execute-before-approval");

        assertThatThrownBy(() -> executionService.execute(waiting.id()))
                .isInstanceOf(InvalidRemediationTransitionException.class);
        verify(runbookExecutor, never()).execute(any(), any());
    }

    @Test
    void rejectsExecutionWhenDeploymentKillSwitchIsDisabled() {
        RemediationTaskService isolatedTaskService = mock(RemediationTaskService.class);
        RemediationRunbookExecutor isolatedExecutor = mock(RemediationRunbookExecutor.class);
        RemediationExecutionService disabledService = new RemediationExecutionService(
                isolatedTaskService,
                mock(InstanceRemediationContextClient.class),
                mock(RemediationPolicyService.class),
                isolatedExecutor,
                false
        );

        assertThatThrownBy(() -> disabledService.execute(42L))
                .isInstanceOf(RemediationPolicyViolationException.class)
                .hasMessageContaining("disabled");

        verifyNoInteractions(isolatedTaskService, isolatedExecutor);
    }

    private RemediationTaskResponse approvedTask(String eventKey) {
        RemediationTaskResponse created = createTask(eventKey);
        return taskService.transitionTask(
                created.id(),
                new TransitionRemediationTaskRequest(
                        RemediationStatus.APPROVED,
                        "Operator approved execution",
                        RemediationActorType.USER,
                        "operator-99"
                )
        );
    }

    private RemediationTaskResponse createTask(String eventKey) {
        return taskService.createPlannedTask(
                new CreateRemediationTaskRequest(
                        eventKey,
                        1L,
                        null,
                        "nginx",
                        RemediationEventType.SERVICE_UNHEALTHY,
                        "nginx failed health checks",
                        null,
                        null
                ),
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
                List.of("nginx"),
                true,
                List.of()
        );
    }
}
