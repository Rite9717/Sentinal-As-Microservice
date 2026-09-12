package com.sentinal.remediation.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;
import software.amazon.awssdk.services.secretsmanager.model.GetSecretValueRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

public class AwsSecretsEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (!Boolean.parseBoolean(environment.getProperty("AWS_SECRETS_ENABLED", "false"))) {
            return;
        }
        String secretId = environment.getProperty("AWS_SECRETS_SECRET_ID", "sentinal/runtime");
        String region = environment.getProperty("AWS_REGION", "us-east-1");
        String endpoint = environment.getProperty("AWS_ENDPOINT_URL", "");
        try (SecretsManagerClient client = client(region, endpoint)) {
            String secret = client.getSecretValue(GetSecretValueRequest.builder().secretId(secretId).build()).secretString();
            environment.getPropertySources().addFirst(new MapPropertySource("aws-secrets-manager", flatten(secret)));
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to load runtime secrets from " + secretId, exception);
        }
    }

    private static SecretsManagerClient client(String region, String endpoint) {
        var builder = SecretsManagerClient.builder().region(Region.of(region));
        if (endpoint != null && !endpoint.isBlank()) {
            builder.endpointOverride(URI.create(endpoint));
        }
        return builder.build();
    }

    private static Map<String, Object> flatten(String secret) throws Exception {
        JsonNode node = new ObjectMapper().readTree(secret);
        Map<String, Object> values = new LinkedHashMap<>();
        Iterator<String> names = node.fieldNames();
        while (names.hasNext()) {
            String name = names.next();
            JsonNode value = node.get(name);
            if (value != null && value.isValueNode()) {
                values.put(name, value.asText());
            }
        }
        return values;
    }
}
