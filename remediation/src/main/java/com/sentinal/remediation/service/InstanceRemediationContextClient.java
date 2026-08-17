package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class InstanceRemediationContextClient {

    private final RestClient restClient;
    private final String instanceServiceUrl;
    private final String internalApiToken;

    public InstanceRemediationContextClient(
            RestClient restClient,
            @Value("${sentinal.services.instance-service-url}") String instanceServiceUrl,
            @Value("${sentinal.internal.api-token}") String internalApiToken
    ) {
        this.restClient = restClient;
        this.instanceServiceUrl = instanceServiceUrl;
        this.internalApiToken = internalApiToken;
    }

    public InstanceRemediationContextDto getContext(Long instanceId) {
        InstanceRemediationContextDto context = restClient.get()
                .uri(instanceServiceUrl + "/api/instances/internal/{id}/remediation-context", instanceId)
                .header("X-Internal-Token", internalApiToken)
                .retrieve()
                .body(InstanceRemediationContextDto.class);
        if (context == null) {
            throw new IllegalStateException("Instance service returned an empty remediation context");
        }
        return context;
    }
}
