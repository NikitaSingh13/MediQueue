package com.mediqueue.patient_service.exception;

/**
 * Exception thrown when the requested resource
 * cannot be found.
 */
public class ResourceNotFoundException extends RuntimeException {

    /**
     * Creates the exception with the missing resource details.
     */
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
