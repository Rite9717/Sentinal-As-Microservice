package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.model.SsmCommandState;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.model.GetCommandInvocationResponse;
import software.amazon.awssdk.services.ssm.model.InvocationDoesNotExistException;

import java.util.Set;

@Service
public class SsmCommandStatusService {

    private static final Set<String> PENDING_STATUSES = Set.of("Pending", "InProgress", "Delayed");

    private final AwsStsService awsStsService;
    private final SsmClientFactory ssmClientFactory;

    public SsmCommandStatusService(
            AwsStsService awsStsService,
            SsmClientFactory ssmClientFactory
    ) {
        this.awsStsService = awsStsService;
        this.ssmClientFactory = ssmClientFactory;
    }

    public SsmCommandResult getStatus(
            RemediationTaskResponse task,
            InstanceRemediationContextDto context
    ) {
        var credentials = awsStsService.assumeRole(
                context.roleArn(),
                context.externalId(),
                "sentinal-verify-" + task.id()
        );
        try (SsmClient ssmClient = ssmClientFactory.create(context.region(), credentials)) {
            GetCommandInvocationResponse response = ssmClient.getCommandInvocation(request -> request
                    .commandId(task.awsExecutionId())
                    .instanceId(context.ec2InstanceId()));
            String status = response.statusAsString();
            SsmCommandState state;
            if ("Success".equals(status)) {
                state = SsmCommandState.SUCCEEDED;
            } else if (PENDING_STATUSES.contains(status)) {
                state = SsmCommandState.PENDING;
            } else {
                state = SsmCommandState.FAILED;
            }
            return new SsmCommandResult(
                    state,
                    status,
                    response.responseCode(),
                    response.standardOutputContent(),
                    response.standardErrorContent()
            );
        } catch (InvocationDoesNotExistException exception) {
            return new SsmCommandResult(SsmCommandState.PENDING, "InvocationNotReady", null, null, null);
        }
    }
}
