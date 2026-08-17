package com.sentinal.remediation.dto;

import java.time.LocalDateTime;
import java.util.List;

public record InstanceRemediationContextDto(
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
        String ssmConnectionState,
        LocalDateTime ssmVerifiedAt,
        boolean remediationEnabled,
        String remediationProfile,
        List<String> allowedSystemdServices,
        boolean readyForRemediation,
        List<String> blockingReasons
) {
}
