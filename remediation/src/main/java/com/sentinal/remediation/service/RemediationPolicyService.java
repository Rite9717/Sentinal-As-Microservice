package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.CreateRemediationTaskRequest;
import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.exception.RemediationPolicyViolationException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RemediationPolicyService {

    private final RunbookRegistry runbookRegistry;

    public RemediationPolicyService(RunbookRegistry runbookRegistry) {
        this.runbookRegistry = runbookRegistry;
    }

    public RemediationPlan plan(
            CreateRemediationTaskRequest request,
            InstanceRemediationContextDto context
    ) {
        requireContextMatches(request, context);
        requireExecutionReady(context);
        requireServiceAllowlisted(request.serviceName(), context.allowedSystemdServices());

        RunbookDefinition definition = runbookRegistry.requireFor(request.eventType());
        String reason = definition.description()
                + "; selected for " + request.eventType()
                + "; target service " + request.serviceName()
                + "; approval policy " + context.remediationProfile();
        return new RemediationPlan(
                definition.runbookKey(),
                definition.version(),
                definition.risk(),
                definition.approvalRequired(),
                reason
        );
    }

    public void validateExecution(
            RemediationTaskResponse task,
            InstanceRemediationContextDto context
    ) {
        if (task == null) {
            throw new RemediationPolicyViolationException("Remediation task is unavailable");
        }
        requireContextMatches(task.instanceId(), task.ownerUserId(), context);
        requireExecutionReady(context);
        requireServiceAllowlisted(task.serviceName(), context.allowedSystemdServices());

        RunbookDefinition definition = runbookRegistry.requireFor(task.eventType());
        if (task.runbookKey() != definition.runbookKey()
                || !definition.version().equals(task.runbookVersion())
                || task.risk() != definition.risk()
                || task.approvalRequired() != definition.approvalRequired()) {
            throw new RemediationPolicyViolationException(
                    "Stored remediation plan no longer matches the approved runbook registry"
            );
        }
    }

    public void validateVerification(
            RemediationTaskResponse task,
            InstanceRemediationContextDto context
    ) {
        if (task == null) {
            throw new RemediationPolicyViolationException("Remediation task is unavailable");
        }
        requireContextMatches(task.instanceId(), task.ownerUserId(), context);
        if (isBlank(context.ec2InstanceId())
                || isBlank(context.region())
                || isBlank(context.roleArn())
                || isBlank(context.prometheusUrl())) {
            throw new RemediationPolicyViolationException("Trusted verification context is incomplete");
        }
    }

    private void requireContextMatches(
            CreateRemediationTaskRequest request,
            InstanceRemediationContextDto context
    ) {
        requireContextMatches(request.instanceId(), null, context);
    }

    private void requireContextMatches(
            Long instanceId,
            Long expectedOwnerUserId,
            InstanceRemediationContextDto context
    ) {
        if (context == null) {
            throw new RemediationPolicyViolationException("Instance remediation context is unavailable");
        }
        if (!instanceId.equals(context.instanceDbId())) {
            throw new RemediationPolicyViolationException("Instance remediation context does not match the event");
        }
        if (context.ownerUserId() == null) {
            throw new RemediationPolicyViolationException("Instance owner is missing from trusted context");
        }
        if (expectedOwnerUserId != null && !expectedOwnerUserId.equals(context.ownerUserId())) {
            throw new RemediationPolicyViolationException("Instance ownership changed after task planning");
        }
    }

    private void requireExecutionReady(InstanceRemediationContextDto context) {
        if (!context.readyForRemediation()) {
            String blockers = context.blockingReasons() == null || context.blockingReasons().isEmpty()
                    ? "readiness requirements are not satisfied"
                    : String.join(", ", context.blockingReasons());
            throw new RemediationPolicyViolationException("Instance is not ready for remediation: " + blockers);
        }
        if (!context.remediationEnabled()) {
            throw new RemediationPolicyViolationException("Remediation is disabled for this instance");
        }
        if (!"MANUAL_APPROVAL".equals(context.remediationProfile())) {
            throw new RemediationPolicyViolationException("Only MANUAL_APPROVAL remediation is currently supported");
        }
        if (!"CONNECTED".equals(context.ssmConnectionState())) {
            throw new RemediationPolicyViolationException("AWS Systems Manager connectivity is not verified");
        }
        if (isBlank(context.ec2InstanceId())
                || isBlank(context.region())
                || isBlank(context.roleArn())
                || isBlank(context.prometheusUrl())) {
            throw new RemediationPolicyViolationException("Trusted AWS execution context is incomplete");
        }
    }

    private void requireServiceAllowlisted(String requestedService, List<String> allowedServices) {
        boolean allowed = allowedServices != null && allowedServices.stream()
                .filter(service -> service != null)
                .map(String::trim)
                .anyMatch(requestedService::equals);
        if (!allowed) {
            throw new RemediationPolicyViolationException(
                    "Service " + requestedService + " is not allowlisted for this instance"
            );
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
