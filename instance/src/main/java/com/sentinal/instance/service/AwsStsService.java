package com.sentinal.instance.service;

import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.services.sts.StsClient;
import software.amazon.awssdk.services.sts.model.AssumeRoleRequest;
import software.amazon.awssdk.services.sts.model.AssumeRoleResponse;
import software.amazon.awssdk.services.sts.model.StsException;

@Service
public class AwsStsService
{
    private final StsClient stsClient;

    public AwsStsService(StsClient stsClient)
    {
        this.stsClient = stsClient;
    }

    public void verifyAssumeRole(String roleArn, String externalId)
    {
        try
        {
            assumeRoleCredentials(roleArn, externalId, "sentinal-verify-session");
        }
        catch (StsException ignored)
        {
            throw ignored;
        }
    }

    public AwsSessionCredentials assumeRoleCredentials(
            String roleArn,
            String externalId,
            String roleSessionName
    ) {
        AssumeRoleRequest.Builder builder = AssumeRoleRequest.builder()
                .roleArn(roleArn)
                .roleSessionName(roleSessionName);
        if (externalId != null && !externalId.isBlank()) {
            builder.externalId(externalId);
        }

        AssumeRoleResponse response = stsClient.assumeRole(builder.build());
        return AwsSessionCredentials.create(
                response.credentials().accessKeyId(),
                response.credentials().secretAccessKey(),
                response.credentials().sessionToken()
        );
    }
}
