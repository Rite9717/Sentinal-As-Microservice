package com.sentinal.instance.service;

import com.sentinal.instance.model.InstanceEntity;
import com.sentinal.instance.model.SsmConnectionState;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.ssm.SsmClient;

@Service
public class AwsSsmService {

    private final AwsStsService awsStsService;

    public AwsSsmService(AwsStsService awsStsService) {
        this.awsStsService = awsStsService;
    }

    public SsmConnectionState getConnectionState(InstanceEntity instance) {
        var sessionCredentials = awsStsService.assumeRoleCredentials(
                instance.getRoleArn(),
                instance.getExternalId(),
                "sentinal-ssm-verify-" + instance.getId()
        );

        try (SsmClient ssmClient = SsmClient.builder()
                .region(Region.of(instance.getRegion()))
                .credentialsProvider(StaticCredentialsProvider.create(sessionCredentials))
                .build()) {
            String status = ssmClient.getConnectionStatus(request -> request
                            .target(instance.getInstanceId()))
                    .statusAsString();
            return "connected".equalsIgnoreCase(status)
                    ? SsmConnectionState.CONNECTED
                    : SsmConnectionState.NOT_CONNECTED;
        }
    }
}
