package com.sentinal.instance.service;

import com.sentinal.instance.dto.Response;
import com.sentinal.instance.model.InstanceEntity;
import com.sentinal.instance.repository.InstanceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InstanceServiceDemoTest {

    @Mock
    private InstanceRepository instanceRepository;

    @Mock
    private AwsStsService awsStsService;

    @Mock
    private MonitoringVerificationService monitoringVerificationService;

    @Mock
    private InstanceRemediationService instanceRemediationService;

    private InstanceService service;

    @BeforeEach
    void setUp() {
        service = new InstanceService(
                instanceRepository,
                awsStsService,
                monitoringVerificationService,
                instanceRemediationService
        );
    }

    @Test
    void provisionDemoCreatesAReadyAllowlistedInstance() {
        when(instanceRepository.findByInstanceIdAndOwnerUserId(InstanceService.DEMO_INSTANCE_ID, 7L))
                .thenReturn(Optional.empty());
        when(instanceRepository.save(any(InstanceEntity.class))).thenAnswer(invocation -> {
            InstanceEntity entity = invocation.getArgument(0);
            entity.setId(21L);
            return entity;
        });

        Response response = service.provisionDemoInstance(7L);

        ArgumentCaptor<InstanceEntity> captor = ArgumentCaptor.forClass(InstanceEntity.class);
        verify(instanceRepository).save(captor.capture());
        verify(instanceRemediationService).provisionInterviewDemoPolicy(captor.getValue());
        assertThat(response.getInstanceId()).isEqualTo(InstanceService.DEMO_INSTANCE_ID);
        assertThat(response.getOnboardingState()).isEqualTo("READY_FOR_MONITORING");
        assertThat(response.getState()).isEqualTo("UP");
        assertThat(response.getName()).contains("Interview demo");
    }

    @Test
    void provisionDemoReusesTheExistingInterviewInstance() {
        InstanceEntity existing = new InstanceEntity();
        existing.setId(21L);
        existing.setOwnerUserId(7L);
        existing.setInstanceId(InstanceService.DEMO_INSTANCE_ID);
        existing.setOnboardingState("READY_FOR_MONITORING");
        existing.setState("UP");
        existing.setName("Interview demo · nginx");
        when(instanceRepository.findByInstanceIdAndOwnerUserId(InstanceService.DEMO_INSTANCE_ID, 7L))
                .thenReturn(Optional.of(existing));

        Response response = service.provisionDemoInstance(7L);

        assertThat(response.getId()).isEqualTo(21L);
        verify(instanceRemediationService).provisionInterviewDemoPolicy(existing);
    }

    @Test
    void interviewDemoIamVerifyDoesNotCallAws() {
        InstanceEntity demo = new InstanceEntity();
        demo.setId(21L);
        demo.setOwnerUserId(7L);
        demo.setInstanceId("i-demodemo0000abcd");
        demo.setRoleArn("arn:aws:iam::123456789012:role/SentinalInterviewDemo");
        demo.setOnboardingState("IAM_ROLE_SUBMITTED");
        when(instanceRepository.findByIdAndOwnerUserId(21L, 7L)).thenReturn(Optional.of(demo));
        when(instanceRepository.save(demo)).thenReturn(demo);

        Response response = service.verifyIamRole(21L, 7L);

        assertThat(response.getOnboardingState()).isEqualTo("IAM_ROLE_VERIFIED");
        verify(awsStsService, never()).verifyAssumeRole(any(), any());
    }
}
