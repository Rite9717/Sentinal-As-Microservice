package com.sentinal.instance.dto;

import com.sentinal.instance.model.RemediationProfile;
import com.sentinal.instance.model.SsmConnectionState;

import java.time.LocalDateTime;
import java.util.List;

public record RemediationContextResponse(
        Long instanceDbId,
        String ec2InstanceId,
        Long ownerUserId,
        String awsAccountId,
        String region,
        String roleArn,
        String externalId,
        String instanceState,
        String onboardingState,
        String prometheusUrl,
        SsmConnectionState ssmConnectionState,
        LocalDateTime ssmVerifiedAt,
        boolean remediationEnabled,
        RemediationProfile remediationProfile,
        List<String> allowedSystemdServices,
        boolean readyForRemediation,
        List<String> blockingReasons
) {
}
