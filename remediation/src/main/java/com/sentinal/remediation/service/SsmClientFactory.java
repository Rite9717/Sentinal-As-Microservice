package com.sentinal.remediation.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.ssm.SsmClient;

import java.net.URI;

@Component
public class SsmClientFactory {

    private final String endpoint;

    public SsmClientFactory(@Value("${sentinal.aws.ssm-endpoint:}") String endpoint) {
        this.endpoint = endpoint;
    }

    public SsmClient create(String region, AwsSessionCredentials credentials) {
        var builder = SsmClient.builder()
                .region(Region.of(region))
                .credentialsProvider(StaticCredentialsProvider.create(credentials));
        if (endpoint != null && !endpoint.isBlank()) {
            builder.endpointOverride(URI.create(endpoint));
        }
        return builder.build();
    }
}
