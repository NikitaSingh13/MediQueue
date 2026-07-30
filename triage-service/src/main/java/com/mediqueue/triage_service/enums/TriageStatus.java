package com.mediqueue.triage_service.enums;

/**
 * Represents the operational state of a patient in the triage queue.
 */
public enum TriageStatus {
    WAITING,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED
}
