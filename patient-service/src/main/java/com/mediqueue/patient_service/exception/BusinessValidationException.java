package com.mediqueue.patient_service.exception;

/**
 * Signals that a request is structurally valid but violates an appointment
 * business rule, such as an invalid status transition.
 */
public class BusinessValidationException extends RuntimeException {

    /**
     * Creates the exception with a client-facing explanation.
     */
    public BusinessValidationException(String message) {
        super(message);
    }
}
