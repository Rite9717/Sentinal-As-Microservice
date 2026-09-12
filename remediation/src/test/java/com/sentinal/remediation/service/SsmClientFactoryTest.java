package com.sentinal.remediation.service;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;

import static org.assertj.core.api.Assertions.assertThat;

class SsmClientFactoryTest {

    @Test
    void acceptsLocalStackEndpointOverride() {
        SsmClientFactory factory = new SsmClientFactory("http://localhost:4566");
        var client = factory.create("us-east-1", AwsSessionCredentials.create("test", "test", "token"));
        assertThat(client).isNotNull();
        client.close();
    }
}
