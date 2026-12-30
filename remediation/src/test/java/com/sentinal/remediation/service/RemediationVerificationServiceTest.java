package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.CreateRemediationTaskRequest;
import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.dto.RemediationVerificationResponse;
import com.sentinal.remediation.dto.ServiceHealthVerificationDto;
import com.sentinal.remediation.dto.TransitionRemediationTaskRequest;
import com.sentinal.remediation.model.RemediationActorType;
import com.sentinal.remediation.model.RemediationEventType;
import com.sentinal.remediation.model.RemediationRisk;
import com.sentinal.remediation.model.RemediationStatus;
import com.sentinal.remediation.model.RemediationVerification;
import com.sentinal.remediation.model.RunbookKey;
import com.sentinal.remediation.model.SsmCommandState;
import com.sentinal.remediation.repository.RemediationStepRepository;
import com.sentinal.remediation.repository.RemediationTaskRepository;
import com.sentinal.remediation.repository.RemediationVerificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@SpringBootTest
class RemediationVerificationServiceTest {

    @Autowired
    private RemediationVerificationService verificationService;

    @Autowired
    private RemediationTaskService taskService;

    @Autowired
    private RemediationVerificationRepository verificationRepository;

    @Autowired
    private RemediationStepRepository stepRepository;

    @Autowired
    private RemediationTaskRepository taskRepository;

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
    void leavesTaskExecutingWhileSsmCommandIsStillRunning() {
        RemediationTaskResponse executing = executingTask("verify-pending");
        stubContext();
        when(commandStatusService.getStatus(executing, context()))
                .thenReturn(new SsmCommandResult(SsmCommandState.PENDING, "InProgress", null, null, null));

        RemediationTaskResponse result = verificationService.verify(executing.id());

        assertThat(result.status()).isEqualTo(RemediationStatus.EXECUTING);
        assertThat(verificationRepository.findByTask_Id(executing.id())).isEmpty();
    }

    @Test
    void closesTaskAfterSsmSuccessAndHealthyServiceEvidence() {
        RemediationTaskResponse executing = executingTask("verify-success");
        stubContext();
        when(commandStatusService.getStatus(executing, context()))
                .thenReturn(successfulCommand());

        RemediationTaskResponse verifying = verificationService.verify(executing.id());
        when(monitoringClient.getServiceHealth(1L, "nginx"))
                .thenReturn(new ServiceHealthVerificationDto("nginx", "HEALTHY", 1.0, null, 22.0, 41.0, 18.0));
        RemediationTaskResponse firstHealthy = verificationService.verify(verifying.id());
        RemediationTaskResponse secondHealthy = verificationService.verify(verifying.id());
        RemediationTaskResponse succeeded = verificationService.verify(verifying.id());

        assertThat(verifying.status()).isEqualTo(RemediationStatus.VERIFYING);
        assertThat(firstHealthy.status()).isEqualTo(RemediationStatus.VERIFYING);
        assertThat(secondHealthy.status()).isEqualTo(RemediationStatus.VERIFYING);
        assertThat(succeeded.status()).isEqualTo(RemediationStatus.SUCCEEDED);
        RemediationVerificationResponse evidence = taskService.getVerification(succeeded.id());
        assertThat(evidence.passed()).isTrue();
        assertThat(evidence.observedServiceStatus()).isEqualTo("HEALTHY");
        assertThat(evidence.commandStatus()).isEqualTo("Success");
        assertThat(evidence.attemptCount()).isEqualTo(3);
        assertThat(evidence.consecutiveHealthyChecks()).isEqualTo(3);
        assertThat(evidence.beforeEvidence()).contains("cpu=88.0");
        assertThat(evidence.afterEvidence()).contains("cpu=22.0");
    }

    @Test
    void staysVerifyingUntilRequiredHealthyChecksAreMet() {
        RemediationTaskResponse executing = executingTask("verify-partial-health");
        stubContext();
        when(commandStatusService.getStatus(executing, context())).thenReturn(successfulCommand());
        RemediationTaskResponse verifying = verificationService.verify(executing.id());
        when(monitoringClient.getServiceHealth(1L, "nginx"))
                .thenReturn(new ServiceHealthVerificationDto("nginx", "HEALTHY", 1.0, null));

        RemediationTaskResponse stillVerifying = verificationService.verify(verifying.id());

        assertThat(stillVerifying.status()).isEqualTo(RemediationStatus.VERIFYING);
        assertThat(taskService.getVerification(stillVerifying.id()).consecutiveHealthyChecks()).isEqualTo(1);
        assertThat(taskService.getVerification(stillVerifying.id()).passed()).isNull();
    }

    @Test
    void escalatesWhenSsmCommandFails() {
        RemediationTaskResponse executing = executingTask("verify-command-failure");
        stubContext();
        when(commandStatusService.getStatus(executing, context()))
                .thenReturn(new SsmCommandResult(
                        SsmCommandState.FAILED,
                        "Failed",
                        1,
                        "",
                        "systemctl failed"
                ));

        RemediationTaskResponse escalated = verificationService.verify(executing.id());

        assertThat(escalated.status()).isEqualTo(RemediationStatus.ESCALATED);
        assertThat(escalated.failureReason()).contains("Failed");
        assertThat(escalated.diagnosticReport()).isNotNull();
        assertThat(escalated.diagnosedAt()).isNotNull();
        RemediationVerificationResponse evidence = taskService.getVerification(escalated.id());
        assertThat(evidence.passed()).isFalse();
        assertThat(evidence.commandResponseCode()).isEqualTo(1);
    }

    @Test
    void escalatesWhenServiceMissesVerificationDeadline() {
        RemediationTaskResponse executing = executingTask("verify-health-timeout");
        stubContext();
        when(commandStatusService.getStatus(executing, context())).thenReturn(successfulCommand());
        RemediationTaskResponse verifying = verificationService.verify(executing.id());

        RemediationVerification stored = verificationRepository.findByTask_Id(verifying.id()).orElseThrow();
        stored.setDeadlineAt(LocalDateTime.now().minusSeconds(1));
        verificationRepository.saveAndFlush(stored);
        when(monitoringClient.getServiceHealth(1L, "nginx"))
                .thenReturn(new ServiceHealthVerificationDto("nginx", "UNHEALTHY", 0.0, null));

        RemediationTaskResponse escalated = verificationService.verify(verifying.id());

        assertThat(escalated.status()).isEqualTo(RemediationStatus.ESCALATED);
        assertThat(escalated.diagnosticReport()).isNotNull();
        assertThat(escalated.diagnosticReport().tailoredSummary()).contains("nginx");
        assertThat(taskService.getVerification(escalated.id()).failureReason())
                .contains("did not become healthy");
    }

    private RemediationTaskResponse executingTask(String eventKey) {
        RemediationTaskResponse created = taskService.createPlannedTask(
                new CreateRemediationTaskRequest(
                        eventKey,
                        1L,
                        null,
                        "nginx",
                        RemediationEventType.SERVICE_UNHEALTHY,
                        "nginx failed health checks",
                        null,
                        "cpu=88.0 memory=71.0 disk=40.0 service=nginx status=UNHEALTHY"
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
        RemediationTaskResponse approved = taskService.transitionTask(
                created.id(),
                new TransitionRemediationTaskRequest(
                        RemediationStatus.APPROVED,
                        "Operator approved execution",
                        RemediationActorType.USER,
                        "operator-99"
                )
        );
        taskService.beginExecution(approved.id());
        return taskService.recordAwsExecution(approved.id(), "command-" + approved.id());
    }

    private void stubContext() {
        when(contextClient.getContext(1L)).thenReturn(context());
    }

    private SsmCommandResult successfulCommand() {
        return new SsmCommandResult(SsmCommandState.SUCCEEDED, "Success", 0, "restarted", "");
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
