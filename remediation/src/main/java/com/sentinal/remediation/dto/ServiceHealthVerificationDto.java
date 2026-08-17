package com.sentinal.remediation.dto;

public record ServiceHealthVerificationDto(
        String serviceName,
        String status,
        Double activeValue,
        String errorMessage
) {
}
