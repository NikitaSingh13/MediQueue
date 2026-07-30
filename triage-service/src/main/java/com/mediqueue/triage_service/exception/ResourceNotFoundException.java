package com.mediqueue.triage_service.exception;

/**
 * Signals that a requested triage record does not exist.
 */
public class ResourceNotFoundException extends RuntimeException {

    /**
     * Creates the exception with the missing triage details.
     */
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
