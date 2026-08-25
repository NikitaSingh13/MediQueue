package com.mediqueue.triage_service.service;

import com.mediqueue.triage_service.dto.request.CreateTriageRequest;
import com.mediqueue.triage_service.dto.request.AppointmentTriageRequest;
import com.mediqueue.triage_service.dto.request.UpdateTriageRequest;
import com.mediqueue.triage_service.dto.response.AppointmentTriageResponse;
import com.mediqueue.triage_service.dto.response.TriageResponse;
import com.mediqueue.triage_service.dto.response.QueueEntryResponse;
import com.mediqueue.triage_service.dto.response.QueuePositionResponse;
import com.mediqueue.triage_service.enums.TriageStatus;

import java.util.List;

/**
 * Defines manual triage CRUD and internal appointment-assessment use cases.
 */
public interface TriageService {

    /**
     * Creates a deterministic triage from staff-supplied severity.
     */
    TriageResponse createTriage(CreateTriageRequest request);

    /**
     * Retrieves a triage by business identifier.
     */
    TriageResponse getTriageById(String triageId);

    /**
     * Retrieves the single triage associated with a patient.
     */
    TriageResponse getTriageByPatientId(String patientId);

    /**
     * Retrieves all triage records.
     */
    List<TriageResponse> getAllTriages();

    /** Retrieves triages assigned to one doctor. */
    List<TriageResponse> getTriagesByDoctorId(String doctorId);

    /** Returns the active, department-scoped queue in canonical order. */
    List<QueueEntryResponse> getActiveQueue(String department);

    /** Calculates a patient's current dynamic position in their department. */
    QueuePositionResponse getQueuePosition(String patientId);

    /** Applies a validated queue lifecycle transition. */
    TriageResponse updateStatus(String triageId, TriageStatus status);

    /** Synchronizes the Java-allocated doctor after AI assessment. */
    void assignDoctor(String patientId, String doctorId);

    /**
     * Updates mutable triage and queue information.
     */
    TriageResponse updateTriage(String triageId, UpdateTriageRequest request);

    /**
     * Permanently deletes a triage.
     */
    void deleteTriage(String triageId);

    /**
     * Uses AI and queue rules to assess an appointment for Patient Service.
     */
    AppointmentTriageResponse assessAppointment(
            AppointmentTriageRequest request);
}
