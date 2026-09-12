package com.sentinal.monitoring.dto;

public record IncidentDto(
        Long id,
        String eventKey,
        String status
) {
}
