package com.sentinal.instance.service;

import com.sentinal.instance.dto.RemediationConfigRequest;
import com.sentinal.instance.dto.RemediationConfigResponse;
import com.sentinal.instance.dto.RemediationContextResponse;
import com.sentinal.instance.model.InstanceEntity;
import com.sentinal.instance.model.InstanceRemediationPolicy;
import com.sentinal.instance.model.RemediationProfile;
import com.sentinal.instance.model.SsmConnectionState;
import com.sentinal.instance.repository.InstanceRemediationPolicyRepository;
import com.sentinal.instance.repository.InstanceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class InstanceRemediationService {

    private static final String READY_FOR_MONITORING = "READY_FOR_MONITORING";

    private final InstanceRepository instanceRepository;
    private final InstanceRemediationPolicyRepository policyRepository;
    private final AwsSsmService awsSsmService;

    public InstanceRemediationService(
            InstanceRepository instanceRepository,
            InstanceRemediationPolicyRepository policyRepository,
            AwsSsmService awsSsmService
    ) {
        this.instanceRepository = instanceRepository;
        this.policyRepository = policyRepository;
        this.awsSsmService = awsSsmService;
    }

    public RemediationConfigResponse configure(
            Long instanceId,
            Long ownerUserId,
            RemediationConfigRequest request
    ) {
        InstanceEntity instance = findOwnedInstance(instanceId, ownerUserId);
        requireMonitoringReady(instance);

        InstanceRemediationPolicy policy = findOrCreatePolicy(instance);
        Set<String> services = normalizeServices(request.allowedSystemdServices());
        if (request.enabled() && services.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "At least one systemd service must be allowlisted before remediation is enabled"
            );
        }
        if (request.enabled() && request.profile() == RemediationProfile.DISABLED) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "An enabled remediation policy cannot use the DISABLED profile"
            );
        }
        if (request.enabled() && policy.getSsmConnectionState() != SsmConnectionState.CONNECTED) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "SSM connectivity must be verified before remediation is enabled"
            );
        }

        policy.setEnabled(request.enabled());
        policy.setProfile(request.enabled() ? request.profile() : RemediationProfile.DISABLED);
        policy.setAllowedSystemdServices(services);
        policy.setUpdatedAt(LocalDateTime.now());
        return toConfigResponse(policyRepository.save(policy));
    }

    public RemediationConfigResponse verifySsm(Long instanceId, Long ownerUserId) {
        InstanceEntity instance = findOwnedInstance(instanceId, ownerUserId);
        requireMonitoringReady(instance);
        if (instance.getRoleArn() == null || instance.getRoleArn().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A verified IAM role is required");
        }

        InstanceRemediationPolicy policy = findOrCreatePolicy(instance);
        try {
            SsmConnectionState connectionState = awsSsmService.getConnectionState(instance);
            policy.setSsmConnectionState(connectionState);
            policy.setSsmVerifiedAt(LocalDateTime.now());
            policy.setSsmError(connectionState == SsmConnectionState.CONNECTED
                    ? null
                    : "The instance is not connected to AWS Systems Manager");
            policy.setUpdatedAt(LocalDateTime.now());
            return toConfigResponse(policyRepository.save(policy));
        } catch (Exception exception) {
            policy.setSsmConnectionState(SsmConnectionState.ERROR);
            policy.setSsmVerifiedAt(LocalDateTime.now());
            policy.setSsmError(safeErrorMessage(exception));
            policy.setUpdatedAt(LocalDateTime.now());
            policyRepository.save(policy);
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to verify SSM connectivity: " + safeErrorMessage(exception)
            );
        }
    }

    public RemediationConfigResponse provisionInterviewDemoPolicy(InstanceEntity instance) {
        InstanceRemediationPolicy policy = findOrCreatePolicy(instance);
        LocalDateTime now = LocalDateTime.now();
        policy.setEnabled(true);
        policy.setProfile(RemediationProfile.MANUAL_APPROVAL);
        policy.setAllowedSystemdServices(new LinkedHashSet<>(List.of("nginx")));
        policy.setSsmConnectionState(SsmConnectionState.CONNECTED);
        policy.setSsmVerifiedAt(now);
        policy.setSsmError(null);
        policy.setUpdatedAt(now);
        return toConfigResponse(policyRepository.save(policy));
    }

    public RemediationConfigResponse getConfiguration(Long instanceId, Long ownerUserId) {
        InstanceEntity instance = findOwnedInstance(instanceId, ownerUserId);
        return toConfigResponse(findOrCreatePolicy(instance));
    }

    public RemediationContextResponse getInternalContext(Long instanceId) {
        InstanceEntity instance = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Instance not found"));
        InstanceRemediationPolicy policy = policyRepository.findByInstance_Id(instanceId)
                .orElseGet(() -> defaultPolicy(instance));

        List<String> blockingReasons = blockingReasons(instance, policy);
        return new RemediationContextResponse(
                instance.getId(),
                instance.getInstanceId(),
                instance.getOwnerUserId(),
                instance.getAwsAccountId(),
                instance.getRegion(),
                instance.getRoleArn(),
                instance.getExternalId(),
                instance.getState(),
                instance.getOnboardingState(),
                instance.getPrometheusUrl(),
                policy.getSsmConnectionState(),
                policy.getSsmVerifiedAt(),
                policy.isEnabled(),
                policy.getProfile(),
                sortedServices(policy),
                blockingReasons.isEmpty(),
                blockingReasons
        );
    }

    private List<String> blockingReasons(InstanceEntity instance, InstanceRemediationPolicy policy) {
        List<String> reasons = new ArrayList<>();
        if (!READY_FOR_MONITORING.equals(instance.getOnboardingState())) {
            reasons.add("Instance monitoring onboarding is incomplete");
        }
        if (instance.getRoleArn() == null || instance.getRoleArn().isBlank()) {
            reasons.add("Cross-account IAM role is missing");
        }
        if (policy.getSsmConnectionState() != SsmConnectionState.CONNECTED) {
            reasons.add("SSM connectivity is not verified");
        }
        if (!policy.isEnabled()) {
            reasons.add("Remediation is disabled");
        }
        if (policy.getProfile() == null || policy.getProfile() == RemediationProfile.DISABLED) {
            reasons.add("No active remediation profile is configured");
        }
        if (policy.getAllowedSystemdServices() == null || policy.getAllowedSystemdServices().isEmpty()) {
            reasons.add("No systemd services are allowlisted");
        }
        if ("TERMINATED".equalsIgnoreCase(instance.getState())) {
            reasons.add("Terminated instances cannot be remediated");
        }
        return List.copyOf(reasons);
    }

    private void requireMonitoringReady(InstanceEntity instance) {
        if (!READY_FOR_MONITORING.equals(instance.getOnboardingState())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Monitoring must be verified before remediation is configured"
            );
        }
    }

    private InstanceEntity findOwnedInstance(Long instanceId, Long ownerUserId) {
        return instanceRepository.findByIdAndOwnerUserId(instanceId, ownerUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Instance not found"));
    }

    private InstanceRemediationPolicy findOrCreatePolicy(InstanceEntity instance) {
        return policyRepository.findByInstance_Id(instance.getId())
                .orElseGet(() -> policyRepository.save(defaultPolicy(instance)));
    }

    private InstanceRemediationPolicy defaultPolicy(InstanceEntity instance) {
        LocalDateTime now = LocalDateTime.now();
        InstanceRemediationPolicy policy = new InstanceRemediationPolicy();
        policy.setInstance(instance);
        policy.setEnabled(false);
        policy.setProfile(RemediationProfile.DISABLED);
        policy.setSsmConnectionState(SsmConnectionState.NOT_VERIFIED);
        policy.setCreatedAt(now);
        policy.setUpdatedAt(now);
        return policy;
    }

    private Set<String> normalizeServices(Set<String> services) {
        if (services == null) {
            return new LinkedHashSet<>();
        }
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        services.stream()
                .filter(service -> service != null && !service.isBlank())
                .map(String::trim)
                .sorted()
                .forEach(normalized::add);
        return normalized;
    }

    private RemediationConfigResponse toConfigResponse(InstanceRemediationPolicy policy) {
        return new RemediationConfigResponse(
                policy.getInstance().getId(),
                policy.isEnabled(),
                policy.getProfile(),
                policy.getSsmConnectionState(),
                policy.getSsmVerifiedAt(),
                policy.getSsmError(),
                sortedServices(policy)
        );
    }

    private List<String> sortedServices(InstanceRemediationPolicy policy) {
        if (policy.getAllowedSystemdServices() == null) {
            return List.of();
        }
        return policy.getAllowedSystemdServices().stream().sorted().toList();
    }

    private String safeErrorMessage(Exception exception) {
        String message = exception.getMessage();
        if (message == null || message.isBlank()) {
            return exception.getClass().getSimpleName();
        }
        return message.length() > 900 ? message.substring(0, 900) : message;
    }
}
