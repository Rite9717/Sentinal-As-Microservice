package com.sentinal.remediation.controller;

import com.sentinal.remediation.dto.CreateRemediationTaskRequest;
import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.model.RemediationEventType;
import com.sentinal.remediation.model.RemediationRisk;
import com.sentinal.remediation.model.RemediationStatus;
import com.sentinal.remediation.model.RunbookKey;
import com.sentinal.remediation.repository.RemediationStepRepository;
import com.sentinal.remediation.repository.RemediationTaskRepository;
import com.sentinal.remediation.repository.RemediationVerificationRepository;
import com.sentinal.remediation.service.InstanceRemediationContextClient;
import com.sentinal.remediation.service.RemediationPlan;
import com.sentinal.remediation.service.RemediationRunbookExecutor;
import com.sentinal.remediation.service.RemediationTaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OperatorRemediationControllerTest {

    @Autowired
    private MockMvc mockMvc;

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
    void requiresJwtForOperatorEndpoints() throws Exception {
        mockMvc.perform(get("/api/remediations/tasks"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listsOnlyAuthenticatedOwnersTasksAndSupportsStatusFilter() throws Exception {
        createTask("owner-waiting", 99L, true, 1L);
        createTask("other-owner", 100L, true, 2L);

        mockMvc.perform(get("/api/remediations/tasks")
                        .with(operatorJwt(99L, "operator@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].eventKey").value("owner-waiting"));

        mockMvc.perform(get("/api/remediations/tasks")
                        .param("status", "SUCCEEDED")
                        .with(operatorJwt(99L, "operator@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void hidesAnotherOwnersTask() throws Exception {
        Long taskId = createTask("private-task", 100L, true);

        mockMvc.perform(get("/api/remediations/tasks/{taskId}", taskId)
                        .with(operatorJwt(99L, "operator@example.com")))
                .andExpect(status().isNotFound());
    }

    @Test
    void approvalRecordsJwtIdentityAndDispatchesRunbook() throws Exception {
        Long taskId = createTask("approve-task", 99L, true);
        InstanceRemediationContextDto context = context(99L);
        when(contextClient.getContext(1L)).thenReturn(context);
        when(runbookExecutor.execute(any(), any())).thenReturn("command-operator-1");

        mockMvc.perform(post("/api/remediations/tasks/{taskId}/approve", taskId)
                        .with(operatorJwt(99L, "operator@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "message": "Reviewed the evidence and approved the nginx restart"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXECUTING"))
                .andExpect(jsonPath("$.awsExecutionId").value("command-operator-1"))
                .andExpect(jsonPath("$.steps[3].actorType").value("USER"))
                .andExpect(jsonPath("$.steps[3].actorId").value("operator@example.com"))
                .andExpect(jsonPath("$.steps[3].toStatus").value("APPROVED"));
    }

    @Test
    void ownerCanRejectPendingTaskWithAuditedReason() throws Exception {
        Long taskId = createTask("reject-task", 99L, true);

        mockMvc.perform(post("/api/remediations/tasks/{taskId}/reject", taskId)
                        .with(operatorJwt(99L, "operator@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "message": "The service is being decommissioned"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.failureReason").value("The service is being decommissioned"))
                .andExpect(jsonPath("$.steps[3].message").value("Rejected: The service is being decommissioned"));
    }

    @Test
    void ownerCanCancelPendingTaskWithAuditedReason() throws Exception {
        Long taskId = createTask("cancel-task", 99L, true);

        mockMvc.perform(post("/api/remediations/tasks/{taskId}/cancel", taskId)
                        .with(operatorJwt(99L, "operator@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "message": "Maintenance window is closed"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.steps[3].actorId").value("operator@example.com"))
                .andExpect(jsonPath("$.steps[3].message").value("Maintenance window is closed"));
    }

    @Test
    void runsDiagnosticsForOwnedTask() throws Exception {
        Long taskId = createTask("diagnose-task", 7L, true);
        when(contextClient.getContext(1L)).thenReturn(context(7L, 1L));

        mockMvc.perform(post("/api/remediations/tasks/{taskId}/diagnose", taskId)
                        .with(operatorJwt(7L, "operator@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(taskId))
                .andExpect(jsonPath("$.diagnosticReport.canExecute").value(false))
                .andExpect(jsonPath("$.diagnosticReport.dependencyImpact.cascadingRiskLevel").exists())
                .andExpect(jsonPath("$.diagnosedAt").exists());
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor operatorJwt(
            Long userId,
            String subject
    ) {
        return jwt().jwt(token -> token.subject(subject).claim("userId", userId));
    }

    private Long createTask(String eventKey, Long ownerUserId, boolean approvalRequired) {
        return createTask(eventKey, ownerUserId, approvalRequired, 1L);
    }

    private Long createTask(String eventKey, Long ownerUserId, boolean approvalRequired, Long instanceId) {
        return taskService.createPlannedTask(
                new CreateRemediationTaskRequest(
                        eventKey,
                        instanceId,
                        10L,
                        "nginx",
                        RemediationEventType.SERVICE_UNHEALTHY,
                        "nginx failed three consecutive health checks",
                        null,
                        null
                ),
                context(ownerUserId, instanceId),
                new RemediationPlan(
                        RunbookKey.RESTART_SYSTEMD_SERVICE,
                        "1",
                        RemediationRisk.MEDIUM,
                        approvalRequired,
                        "Approved deterministic service restart runbook"
                )
        ).id();
    }

    private InstanceRemediationContextDto context(Long ownerUserId) {
        return context(ownerUserId, 1L);
    }

    private InstanceRemediationContextDto context(Long ownerUserId, Long instanceId) {
        return new InstanceRemediationContextDto(
                instanceId,
                "i-1234567890abcdef0",
                ownerUserId,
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
