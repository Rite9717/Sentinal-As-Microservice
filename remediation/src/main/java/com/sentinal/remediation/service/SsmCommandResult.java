package com.sentinal.remediation.service;

import com.sentinal.remediation.model.SsmCommandState;

public record SsmCommandResult(
        SsmCommandState state,
        String status,
        Integer responseCode,
        String standardOutput,
        String standardError
) {
}
