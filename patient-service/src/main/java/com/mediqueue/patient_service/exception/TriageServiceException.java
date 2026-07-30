package com.mediqueue.patient_service.exception;

/**
 * Translates failures at the Patient-to-Triage service boundary into either
 * bad-gateway or service-unavailable responses.
 */
public class TriageServiceException extends RuntimeException {

    /** Distinguishes connectivity failures from invalid downstream responses. */
    private final boolean unavailable;

    /**
     * Preserves the downstream cause while recording how it should map to HTTP.
     */
    public TriageServiceException(String message,
                                  boolean unavailable,
                                  Throwable cause) {
        super(message, cause);
        this.unavailable = unavailable;
    }

    /**
     * @return whether Triage Service could not be reached
     */
    public boolean isUnavailable() {
        return unavailable;
    }
}
