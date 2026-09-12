package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.AgentResolutionPlan;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.model.RemediationEventType;
import com.sentinal.remediation.model.RemediationStatus;
import com.sentinal.remediation.model.RunbookKey;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class AgentAutonomyService {

    private final AgentClient agentClient;
    private final RemediationTaskService taskService;
    private final RemediationExecutionService executionService;
    private final boolean autonomyEnabled;

    public AgentAutonomyService(
            AgentClient agentClient,
            RemediationTaskService taskService,
            RemediationExecutionService executionService,
            @Value("${sentinal.agent.autonomy-enabled:false}") boolean autonomyEnabled
    ) {
        this.agentClient = agentClient;
        this.taskService = taskService;
        this.executionService = executionService;
        this.autonomyEnabled = autonomyEnabled;
    }

    public RemediationTaskResponse maybeResolve(RemediationTaskResponse created) {
        if (!autonomyEnabled || created == null) {
            return created;
        }
        AgentResolutionPlan plan = agentClient.resolve(created);
        boolean shouldAct = "approve_existing_runbook".equals(plan.agentAction())
                && created.eventType() == RemediationEventType.SERVICE_UNHEALTHY
                && created.runbookKey() == RunbookKey.RESTART_SYSTEMD_SERVICE
                && created.status() == RemediationStatus.WAITING_APPROVAL;
        taskService.recordAgentPlan(created.id(), plan.summary(), plan.joinedInterventions(), false);
        if (!shouldAct) {
            return taskService.getTask(created.id());
        }
        try {
            taskService.approveAsAgent(created.id(), plan.summary());
            try {
                executionService.execute(created.id());
            } catch (Exception executionException) {
                log.warn("Agent approved task {} but execution stayed blocked: {}", created.id(), executionException.getMessage());
                taskService.recordAgentPlan(
                        created.id(),
                        plan.summary(),
                        plan.joinedInterventions() + "\n" + executionException.getMessage(),
                        true
                );
            }
        } catch (Exception exception) {
            log.warn("Agent could not apply the allowlisted runbook for task {}: {}", created.id(), exception.getMessage());
        }
        return taskService.getTask(created.id());
    }
}
