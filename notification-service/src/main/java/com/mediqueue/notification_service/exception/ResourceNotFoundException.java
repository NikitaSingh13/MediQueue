package com.mediqueue.notification_service.exception;

/**
 * Signals that a requested notification record does not exist.
 */
public class ResourceNotFoundException extends RuntimeException {

    /**
     * Creates the exception with the missing notification details.
     */
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
