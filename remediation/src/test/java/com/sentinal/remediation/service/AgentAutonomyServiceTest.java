package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.AgentResolutionPlan;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.exception.RemediationPolicyViolationException;
import com.sentinal.remediation.model.RemediationEventType;
import com.sentinal.remediation.model.RemediationRisk;
import com.sentinal.remediation.model.RemediationStatus;
import com.sentinal.remediation.model.RunbookKey;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AgentAutonomyServiceTest {

    @Test
    void disabledAutonomyDoesNotAct() {
        AgentClient agentClient = mock(AgentClient.class);
        RemediationTaskService taskService = mock(RemediationTaskService.class);
        RemediationExecutionService executionService = mock(RemediationExecutionService.class);
        AgentAutonomyService service = new AgentAutonomyService(agentClient, taskService, executionService, false);

        service.maybeResolve(task(RemediationStatus.WAITING_APPROVAL));

        verify(agentClient, never()).resolve(any());
        verify(executionService, never()).execute(any());
    }

    @Test
    void allowedUnhealthyTaskIsApprovedAndExecutionFailureIsRecorded() {
        AgentClient agentClient = mock(AgentClient.class);
        RemediationTaskService taskService = mock(RemediationTaskService.class);
        RemediationExecutionService executionService = mock(RemediationExecutionService.class);
        RemediationTaskResponse created = task(RemediationStatus.WAITING_APPROVAL);
        when(agentClient.resolve(created)).thenReturn(new AgentResolutionPlan(
                "Apply allowlisted restart",
                "approve_existing_runbook",
                List.of("Enable AWS if needed")
        ));
        when(executionService.execute(42L)).thenThrow(new RemediationPolicyViolationException("AWS remediation execution is disabled"));
        when(taskService.getTask(42L)).thenReturn(created);
        AgentAutonomyService service = new AgentAutonomyService(agentClient, taskService, executionService, true);

        service.maybeResolve(created);

        verify(taskService).approveAsAgent(eq(42L), eq("Apply allowlisted restart"));
        verify(taskService).recordAgentPlan(eq(42L), eq("Apply allowlisted restart"), eq("Enable AWS if needed"), eq(false));
        verify(taskService).recordAgentPlan(eq(42L), eq("Apply allowlisted restart"), eq("Enable AWS if needed\nAWS remediation execution is disabled"), eq(true));
    }

    private RemediationTaskResponse task(RemediationStatus status) {
        LocalDateTime now = LocalDateTime.now();
        return new RemediationTaskResponse(
                42L, "event-1", 1L, 11L, 7L, "nginx",
                RemediationEventType.SERVICE_UNHEALTHY,
                RunbookKey.RESTART_SYSTEMD_SERVICE,
                RemediationRisk.MEDIUM,
                status,
                "nginx failed",
                "1",
                true,
                "plan",
                null,
                null,
                now,
                "cpu=80",
                0,
                now,
                now,
                null,
                null,
                null,
                false,
                null,
                null,
                List.of()
        );
    }
}
