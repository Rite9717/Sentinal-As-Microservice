package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.CreateRemediationTaskRequest;
import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.dto.TransitionRemediationTaskRequest;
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

@SpringBootTest
class RemediationStartupReconcilerTest {

    @Autowired
    private RemediationStartupReconciler reconciler;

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
    private SsmCommandStatusService commandStatusService;

    @MockitoBean
    private MonitoringVerificationClient monitoringClient;

    @BeforeEach
    void cleanDatabase() {
        verificationRepository.deleteAll();
        stepRepository.deleteAll();
        taskRepository.deleteAll();
    }

    @Test
    void escalatesExecutingTaskThatNeverReceivedACommandId() {
        RemediationTaskResponse created = taskService.createPlannedTask(
                new CreateRemediationTaskRequest(
                        "reconcile-missing-command",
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
        taskService.transitionTask(
                created.id(),
                new TransitionRemediationTaskRequest(
                        RemediationStatus.APPROVED,
                        "Operator approved execution",
                        RemediationActorType.USER,
                        "operator-99"
                )
        );
        taskService.beginExecution(created.id());

        int processed = reconciler.reconcileInFlightTasks();

        assertThat(processed).isEqualTo(1);
        assertThat(taskService.getTask(created.id()).status()).isEqualTo(RemediationStatus.ESCALATED);
        assertThat(taskService.getTask(created.id()).failureReason()).contains("no SSM command ID");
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
