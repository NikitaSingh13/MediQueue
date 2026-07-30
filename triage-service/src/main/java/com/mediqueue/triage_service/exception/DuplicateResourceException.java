package com.mediqueue.triage_service.exception;

/**
 * Signals that creating a triage would violate a uniqueness rule.
 */
public class DuplicateResourceException extends RuntimeException {

    /**
     * Creates the exception with a client-facing conflict explanation.
     */
    public DuplicateResourceException(String message) {
        super(message);
    }
}
