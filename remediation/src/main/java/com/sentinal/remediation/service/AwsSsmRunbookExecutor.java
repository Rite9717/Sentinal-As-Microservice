package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.exception.RemediationPolicyViolationException;
import com.sentinal.remediation.model.RunbookKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.model.Command;
import software.amazon.awssdk.services.ssm.model.SendCommandRequest;
import software.amazon.awssdk.services.ssm.model.SendCommandResponse;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class AwsSsmRunbookExecutor implements RemediationRunbookExecutor {

    private static final Pattern SAFE_SERVICE_NAME = Pattern.compile("[a-zA-Z0-9_.@-]+");

    private final AwsStsService awsStsService;
    private final SsmClientFactory ssmClientFactory;
    private final int commandTimeoutSeconds;

    public AwsSsmRunbookExecutor(
            AwsStsService awsStsService,
            SsmClientFactory ssmClientFactory,
            @Value("${sentinal.aws.ssm-command-timeout-seconds:300}") int commandTimeoutSeconds
    ) {
        this.awsStsService = awsStsService;
        this.ssmClientFactory = ssmClientFactory;
        this.commandTimeoutSeconds = commandTimeoutSeconds;
    }

    @Override
    public String execute(RemediationTaskResponse task, InstanceRemediationContextDto context) {
        if (task.runbookKey() != RunbookKey.RESTART_SYSTEMD_SERVICE) {
            throw new RemediationPolicyViolationException("Unsupported executable runbook " + task.runbookKey());
        }
        String serviceName = normalizedServiceName(task.serviceName());
        var credentials = awsStsService.assumeRole(
                context.roleArn(),
                context.externalId(),
                "sentinal-remediation-" + task.id()
        );

        try (SsmClient ssmClient = ssmClientFactory.create(context.region(), credentials)) {
            SendCommandRequest request = SendCommandRequest.builder()
                    .documentName("AWS-RunShellScript")
                    .instanceIds(context.ec2InstanceId())
                    .comment("Sentinal remediation task " + task.id())
                    .timeoutSeconds(commandTimeoutSeconds)
                    .parameters(Map.of(
                            "commands",
                            List.of("systemctl restart " + serviceName)
                    ))
                    .build();
            SendCommandResponse response = ssmClient.sendCommand(request);
            Command command = response.command();
            if (command == null || command.commandId() == null || command.commandId().isBlank()) {
                throw new IllegalStateException("AWS Systems Manager returned no command ID");
            }
            return command.commandId();
        }
    }

    private String normalizedServiceName(String serviceName) {
        if (serviceName == null || !SAFE_SERVICE_NAME.matcher(serviceName).matches()) {
            throw new RemediationPolicyViolationException("Unsafe systemd service name");
        }
        return serviceName.endsWith(".service") ? serviceName : serviceName + ".service";
    }
}
