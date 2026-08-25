package com.mediqueue.patient_service.service;

import com.mediqueue.patient_service.dto.request.CreateAppointmentRequest;
import com.mediqueue.patient_service.dto.request.UpdateAppointmentRequest;
import com.mediqueue.patient_service.dto.response.AppointmentResponse;

import java.util.List;

/**
 * Defines appointment use cases independently of their controller and
 * persistence implementation.
 */
public interface AppointmentService {

    /**
     * Creates an appointment only after validation and triage assessment.
     */
    AppointmentResponse createAppointment(
            String patientId,
            CreateAppointmentRequest request);

    /**
     * Retrieves one appointment by its business identifier.
     */
    AppointmentResponse getAppointmentById(String appointmentId);

    /**
     * Retrieves every appointment.
     */
    List<AppointmentResponse> getAllAppointments();

    /**
     * Retrieves a patient's appointments in chronological order.
     */
    List<AppointmentResponse> getAppointmentsByPatientId(
            String patientId);

    /** Retrieves appointments assigned to a doctor. */
    List<AppointmentResponse> getAppointmentsByDoctorId(String doctorId);

    /**
     * Updates appointment details after enforcing lifecycle rules.
     */
    AppointmentResponse updateAppointment(
            String appointmentId,
            UpdateAppointmentRequest request);

    /**
     * Permanently deletes an appointment.
     */
    void deleteAppointment(String appointmentId);
}
