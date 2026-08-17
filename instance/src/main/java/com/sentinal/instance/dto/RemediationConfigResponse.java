package com.sentinal.instance.dto;

import com.sentinal.instance.model.RemediationProfile;
import com.sentinal.instance.model.SsmConnectionState;

import java.time.LocalDateTime;
import java.util.List;

public record RemediationConfigResponse(
        Long instanceId,
        boolean enabled,
        RemediationProfile profile,
        SsmConnectionState ssmConnectionState,
        LocalDateTime ssmVerifiedAt,
        String ssmError,
        List<String> allowedSystemdServices
) {
}
