package com.sentinal.remediation.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;

import java.net.URI;

@Configuration
public class SqsClientConfig {

    @Bean
    @ConditionalOnProperty(prefix = "sentinal.dispatch", name = "sqs-listener-enabled", havingValue = "true")
    SqsClient sqsClient(
            @Value("${sentinal.aws.region:us-east-1}") String region,
            @Value("${sentinal.aws.endpoint:}") String endpoint
    ) {
        var builder = SqsClient.builder().region(Region.of(region));
        if (endpoint != null && !endpoint.isBlank()) {
            builder.endpointOverride(URI.create(endpoint));
        }
        return builder.build();
    }
}
