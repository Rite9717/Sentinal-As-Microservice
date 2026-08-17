package com.sentinal.monitoring.dto;

public record RemediationTaskDto(
        Long id,
        String eventKey,
        String status
) {
}
