package com.sentinal.remediation.exception;

import com.sentinal.remediation.model.RemediationStatus;

public class InvalidRemediationTransitionException extends RuntimeException {

    public InvalidRemediationTransitionException(RemediationStatus current, RemediationStatus target) {
        super("Invalid remediation transition: " + current + " -> " + target);
    }
}
