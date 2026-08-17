package com.sentinal.remediation.exception;

public class RemediationTaskNotFoundException extends RuntimeException {

    public RemediationTaskNotFoundException(Long id) {
        super("Remediation task " + id + " was not found");
    }

    public RemediationTaskNotFoundException(String eventKey) {
        super("Remediation task for eventKey " + eventKey + " was not found");
    }
}
