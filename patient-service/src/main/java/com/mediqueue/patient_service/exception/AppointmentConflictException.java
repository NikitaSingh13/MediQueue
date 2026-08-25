package com.mediqueue.patient_service.exception;

/**
 * Represents a database-enforced appointment concurrency conflict without
 * exposing provider-specific persistence details to API clients.
 */
public class AppointmentConflictException extends RuntimeException {

    public AppointmentConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
