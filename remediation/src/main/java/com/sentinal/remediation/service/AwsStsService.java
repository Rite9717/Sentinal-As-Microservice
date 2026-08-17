package com.sentinal.remediation.service;

import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.services.sts.StsClient;
import software.amazon.awssdk.services.sts.model.AssumeRoleRequest;
import software.amazon.awssdk.services.sts.model.AssumeRoleResponse;

@Service
public class AwsStsService {

    private final StsClient stsClient;

    public AwsStsService(StsClient stsClient) {
        this.stsClient = stsClient;
    }

    public AwsSessionCredentials assumeRole(
            String roleArn,
            String externalId,
            String sessionName
    ) {
        AssumeRoleRequest.Builder request = AssumeRoleRequest.builder()
                .roleArn(roleArn)
                .roleSessionName(sessionName);
        if (externalId != null && !externalId.isBlank()) {
            request.externalId(externalId);
        }
        AssumeRoleResponse response = stsClient.assumeRole(request.build());
        if (response.credentials() == null) {
            throw new IllegalStateException("AWS STS returned no temporary credentials");
        }
        return AwsSessionCredentials.create(
                response.credentials().accessKeyId(),
                response.credentials().secretAccessKey(),
                response.credentials().sessionToken()
        );
    }
}
