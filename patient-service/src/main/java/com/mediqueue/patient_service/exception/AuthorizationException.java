package com.mediqueue.patient_service.exception;

/**
 * Raised when an authenticated caller lacks the role or resource ownership
 * required for an operation.
 */
public class AuthorizationException extends RuntimeException {

    public AuthorizationException(String message) {
        super(message);
    }
}
