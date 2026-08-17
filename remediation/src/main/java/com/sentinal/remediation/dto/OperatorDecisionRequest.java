package com.sentinal.remediation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OperatorDecisionRequest(
        @NotBlank @Size(max = 1000) String message
) {
}
