package com.sentinal.remediation.exception;

public class DuplicateRemediationEventException extends RuntimeException {

    public DuplicateRemediationEventException(String eventKey) {
        super("A remediation task already exists for eventKey " + eventKey);
    }
}
