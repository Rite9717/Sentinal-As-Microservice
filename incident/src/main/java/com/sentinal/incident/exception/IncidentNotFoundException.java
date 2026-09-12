package com.sentinal.incident.exception;

public class IncidentNotFoundException extends RuntimeException {

    public IncidentNotFoundException(Long id) {
        super("Incident " + id + " was not found");
    }

    public IncidentNotFoundException(String eventKey) {
        super("Incident for event key " + eventKey + " was not found");
    }
}
