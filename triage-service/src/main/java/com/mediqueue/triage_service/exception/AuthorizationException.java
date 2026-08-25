package com.mediqueue.triage_service.exception;

/** Raised when an authenticated caller cannot access a triage resource. */
public class AuthorizationException extends RuntimeException {

    public AuthorizationException(String message) {
        super(message);
    }
}
