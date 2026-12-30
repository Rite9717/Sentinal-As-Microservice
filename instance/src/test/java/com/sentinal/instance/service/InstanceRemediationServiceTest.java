package com.sentinal.instance.service;

import com.sentinal.instance.dto.RemediationConfigRequest;
import com.sentinal.instance.dto.RemediationContextResponse;
import com.sentinal.instance.model.InstanceEntity;
import com.sentinal.instance.model.InstanceRemediationPolicy;
import com.sentinal.instance.model.RemediationProfile;
import com.sentinal.instance.model.SsmConnectionState;
import com.sentinal.instance.repository.InstanceRemediationPolicyRepository;
import com.sentinal.instance.repository.InstanceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InstanceRemediationServiceTest {

    @Mock
    private InstanceRepository instanceRepository;

    @Mock
    private InstanceRemediationPolicyRepository policyRepository;

    @Mock
    private AwsSsmService awsSsmService;

    private InstanceRemediationService service;
    private InstanceEntity instance;

    @BeforeEach
    void setUp() {
        service = new InstanceRemediationService(instanceRepository, policyRepository, awsSsmService);
        instance = readyInstance();
    }

    @Test
    void internalContextExplainsWhyRemediationIsBlocked() {
        when(instanceRepository.findById(1L)).thenReturn(Optional.of(instance));
        when(policyRepository.findByInstance_Id(1L)).thenReturn(Optional.empty());

        RemediationContextResponse context = service.getInternalContext(1L);

        assertThat(context.readyForRemediation()).isFalse();
        assertThat(context.blockingReasons()).contains(
                "SSM connectivity is not verified",
                "Remediation is disabled",
                "No systemd services are allowlisted"
        );
    }

    @Test
    void refusesToEnableRemediationBeforeSsmVerification() {
        InstanceRemediationPolicy policy = disabledPolicy(instance);
        when(instanceRepository.findByIdAndOwnerUserId(1L, 7L)).thenReturn(Optional.of(instance));
        when(policyRepository.findByInstance_Id(1L)).thenReturn(Optional.of(policy));

        assertThatThrownBy(() -> service.configure(
                1L,
                7L,
                new RemediationConfigRequest(true, RemediationProfile.MANUAL_APPROVAL, Set.of("nginx"))
        )).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("SSM connectivity must be verified");
    }

    @Test
    void connectedAllowlistedPolicyIsReadyForRemediation() {
        InstanceRemediationPolicy policy = disabledPolicy(instance);
        policy.setEnabled(true);
        policy.setProfile(RemediationProfile.MANUAL_APPROVAL);
        policy.setSsmConnectionState(SsmConnectionState.CONNECTED);
        policy.setAllowedSystemdServices(new LinkedHashSet<>(Set.of("nginx")));
        when(instanceRepository.findById(1L)).thenReturn(Optional.of(instance));
        when(policyRepository.findByInstance_Id(1L)).thenReturn(Optional.of(policy));

        RemediationContextResponse context = service.getInternalContext(1L);

        assertThat(context.readyForRemediation()).isTrue();
        assertThat(context.blockingReasons()).isEmpty();
        assertThat(context.allowedSystemdServices()).containsExactly("nginx");
    }

    @Test
    void ssmVerificationPersistsConnectedState() {
        InstanceRemediationPolicy policy = disabledPolicy(instance);
        when(instanceRepository.findByIdAndOwnerUserId(1L, 7L)).thenReturn(Optional.of(instance));
        when(policyRepository.findByInstance_Id(1L)).thenReturn(Optional.of(policy));
        when(awsSsmService.getConnectionState(instance)).thenReturn(SsmConnectionState.CONNECTED);
        when(policyRepository.save(any(InstanceRemediationPolicy.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.verifySsm(1L, 7L);

        assertThat(response.ssmConnectionState()).isEqualTo(SsmConnectionState.CONNECTED);
        assertThat(response.ssmVerifiedAt()).isNotNull();
    }

    @Test
    void interviewDemoPolicyIsReadyWithoutCallingAws() {
        InstanceRemediationPolicy policy = disabledPolicy(instance);
        when(policyRepository.findByInstance_Id(1L)).thenReturn(Optional.of(policy));
        when(policyRepository.save(any(InstanceRemediationPolicy.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.provisionInterviewDemoPolicy(instance);

        assertThat(response.enabled()).isTrue();
        assertThat(response.profile()).isEqualTo(RemediationProfile.MANUAL_APPROVAL);
        assertThat(response.ssmConnectionState()).isEqualTo(SsmConnectionState.CONNECTED);
        assertThat(response.allowedSystemdServices()).containsExactly("nginx");
    }

    private InstanceEntity readyInstance() {
        InstanceEntity entity = new InstanceEntity();
        entity.setId(1L);
        entity.setOwnerUserId(7L);
        entity.setAwsAccountId("123456789012");
        entity.setInstanceId("i-1234567890abcdef0");
        entity.setRegion("us-east-1");
        entity.setState("UP");
        entity.setOnboardingState("READY_FOR_MONITORING");
        entity.setRoleArn("arn:aws:iam::123456789012:role/SentinalRole");
        entity.setExternalId("external-id");
        return entity;
    }

    private InstanceRemediationPolicy disabledPolicy(InstanceEntity entity) {
        InstanceRemediationPolicy policy = new InstanceRemediationPolicy();
        policy.setId(3L);
        policy.setInstance(entity);
        policy.setEnabled(false);
        policy.setProfile(RemediationProfile.DISABLED);
        policy.setSsmConnectionState(SsmConnectionState.NOT_VERIFIED);
        policy.setCreatedAt(LocalDateTime.now());
        policy.setUpdatedAt(LocalDateTime.now());
        return policy;
    }
}
