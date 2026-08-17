package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.CreateRemediationTaskRequest;
import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import org.springframework.stereotype.Service;

@Service
public class RemediationOrchestrationService {

    private final InstanceRemediationContextClient contextClient;
    private final RemediationPolicyService policyService;
    private final RemediationTaskService taskService;

    public RemediationOrchestrationService(
            InstanceRemediationContextClient contextClient,
            RemediationPolicyService policyService,
            RemediationTaskService taskService
    ) {
        this.contextClient = contextClient;
        this.policyService = policyService;
        this.taskService = taskService;
    }

    public RemediationTaskResponse createAndPlan(CreateRemediationTaskRequest request) {
        InstanceRemediationContextDto context = contextClient.getContext(request.instanceId());
        RemediationPlan plan = policyService.plan(request, context);
        return taskService.createPlannedTask(request, context, plan);
    }
}
