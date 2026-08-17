package com.sentinal.remediation.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sts.StsClient;

@Configuration
public class AwsConfig {

    @Bean
    public StsClient stsClient(@Value("${sentinal.aws.region}") String awsRegion) {
        return StsClient.builder().region(Region.of(awsRegion)).build();
    }
}
