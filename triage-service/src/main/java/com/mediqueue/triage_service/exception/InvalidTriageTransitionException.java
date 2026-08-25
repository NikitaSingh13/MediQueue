package com.mediqueue.triage_service.exception;

/** Raised when a queue state change violates the supported lifecycle. */
public class InvalidTriageTransitionException extends RuntimeException {
    public InvalidTriageTransitionException(String message) {
        super(message);
    }
}
