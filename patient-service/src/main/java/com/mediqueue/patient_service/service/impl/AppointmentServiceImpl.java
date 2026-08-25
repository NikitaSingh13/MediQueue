package com.mediqueue.patient_service.service.impl;

import com.mediqueue.patient_service.client.NotificationClient;
import com.mediqueue.patient_service.client.TriageClient;
import com.mediqueue.patient_service.client.dto.NotificationRequest;
import com.mediqueue.patient_service.client.dto.TriageAssessmentRequest;
import com.mediqueue.patient_service.client.dto.TriageAssessmentResponse;
import com.mediqueue.patient_service.client.dto.AssignTriageDoctorRequest;
import com.mediqueue.patient_service.dto.request.CreateAppointmentRequest;
import com.mediqueue.patient_service.dto.request.UpdateAppointmentRequest;
import com.mediqueue.patient_service.dto.response.AppointmentResponse;
import com.mediqueue.patient_service.entity.Appointment;
import com.mediqueue.patient_service.entity.Patient;
import com.mediqueue.patient_service.enums.AppointmentStatus;
import com.mediqueue.patient_service.exception.BusinessValidationException;
import com.mediqueue.patient_service.exception.AppointmentConflictException;
import com.mediqueue.patient_service.exception.DuplicateResourceException;
import com.mediqueue.patient_service.exception.ResourceNotFoundException;
import com.mediqueue.patient_service.exception.TriageServiceException;
import com.mediqueue.patient_service.mapper.AppointmentMapper;
import com.mediqueue.patient_service.repository.AppointmentRepository;
import com.mediqueue.patient_service.repository.PatientRepository;
import com.mediqueue.patient_service.service.AppointmentService;
import com.mediqueue.patient_service.service.DoctorAllocationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import feign.FeignException;
import feign.RetryableException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Implements appointment scheduling, lifecycle rules, persistence, and the
 * synchronous Triage Service collaboration.
 *
 * {@code @Transactional} makes each public write operation atomic within
 * Patient Service's database; it does not span Triage Service's database.
 */
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class AppointmentServiceImpl implements AppointmentService {

    /** Stores appointments and checks doctor-slot uniqueness. */
    private final AppointmentRepository appointmentRepository;
    /** Verifies that the gateway identity belongs to a registered patient. */
    private final PatientRepository patientRepository;
    /** Converts between API models and persistence entities. */
    private final AppointmentMapper appointmentMapper;
    /** Invokes Triage Service through Eureka-backed OpenFeign. */
    private final TriageClient triageClient;
    /** Stores appointment event notifications through OpenFeign. */
    private final NotificationClient notificationClient;
    private final DoctorAllocationService doctorAllocationService;

    /**
     * Creates an appointment only after patient, time, slot, and triage checks.
     * Calling triage before saving prevents an appointment without an assessment.
     */
    @Override
    public AppointmentResponse createAppointment(
            String patientId,
            CreateAppointmentRequest request) {

        log.info("Creating appointment for patient {} with doctor {}",
                patientId, request.getDoctorId());

        findPatient(patientId);
        validateFutureDateTime(
                request.getAppointmentDate(),
                request.getAppointmentTime());
        // This remote call must succeed before the local appointment is persisted.
        TriageAssessmentResponse triage =
                requestTriageAssessment(patientId, request);

        String allocatedDoctorId = doctorAllocationService.allocate(
                request.getDoctorId(), triage.getRecommendedDepartment(),
                request.getAppointmentDate(), request.getAppointmentTime())
                .getDoctorId();
        triageClient.assignDoctor(patientId,
                new AssignTriageDoctorRequest(allocatedDoctorId));

        Appointment appointment = appointmentMapper.toEntity(request);
        appointment.setPatientId(patientId);
        appointment.setDoctorId(allocatedDoctorId);
        appointment.setAppointmentStatus(AppointmentStatus.SCHEDULED);

        try {
            appointment = appointmentRepository.save(appointment);
            appointment.setAppointmentId(
                    generateAppointmentId(appointment.getId()));
            appointment = appointmentRepository.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException exception) {
            throw new AppointmentConflictException(
                    "Doctor slot is already booked.", exception);
        }

        log.info("Appointment created successfully with ID {}",
                appointment.getAppointmentId());

        sendAppointmentNotification(
                appointment,
                AppointmentStatus.SCHEDULED);

        AppointmentResponse response =
                appointmentMapper.toResponse(appointment);
        response.setPriority(triage.getPriority());
        response.setEstimatedWaitTime(
                triage.getEstimatedWaitTime());
        response.setRecommendedDepartment(
                triage.getRecommendedDepartment());
        response.setQueuePosition(triage.getQueuePosition());

        return response;
    }

    /**
     * Retrieves one appointment without opening a write transaction.
     */
    @Override
    @Transactional(readOnly = true)
    public AppointmentResponse getAppointmentById(
            String appointmentId) {

        return appointmentMapper.toResponse(
                findAppointment(appointmentId));
    }

    /**
     * Retrieves all appointments using a read-only transaction.
     */
    @Override
    @Transactional(readOnly = true)
    public List<AppointmentResponse> getAllAppointments() {

        return appointmentRepository.findAll()
                .stream()
                .map(appointmentMapper::toResponse)
                .toList();
    }

    /**
     * Validates the patient and returns their appointments chronologically.
     */
    @Override
    @Transactional(readOnly = true)
    public List<AppointmentResponse> getAppointmentsByPatientId(
            String patientId) {

        validatePatientExists(patientId);

        return appointmentRepository
                .findAllByPatientIdOrderByAppointmentDateAscAppointmentTimeAsc(
                        patientId)
                .stream()
                .map(appointmentMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppointmentResponse> getAppointmentsByDoctorId(
            String doctorId) {
        return appointmentRepository
                .findAllByDoctorIdOrderByAppointmentDateAscAppointmentTimeAsc(
                        doctorId)
                .stream()
                .map(appointmentMapper::toResponse)
                .toList();
    }

    /**
     * Updates an appointment after enforcing allowed status and slot rules.
     */
    @Override
    public AppointmentResponse updateAppointment(
            String appointmentId,
            UpdateAppointmentRequest request) {

        Appointment appointment = findAppointment(appointmentId);
        AppointmentStatus currentStatus =
                appointment.getAppointmentStatus();

        validateStatusTransition(
                currentStatus,
                request.getAppointmentStatus());

        if (request.getAppointmentStatus()
                != AppointmentStatus.CANCELLED
                && request.getAppointmentStatus()
                != AppointmentStatus.COMPLETED) {

            validateFutureDateTime(
                    request.getAppointmentDate(),
                    request.getAppointmentTime());

            if (!appointment.getDoctorId().equals(request.getDoctorId())) {
                doctorAllocationService.validateForAssignment(
                        request.getDoctorId(), request.getAppointmentDate(),
                        request.getAppointmentTime());
            }

            if (appointmentRepository
                    .existsByDoctorIdAndAppointmentDateAndAppointmentTimeAndAppointmentIdNot(
                            request.getDoctorId(),
                            request.getAppointmentDate(),
                            request.getAppointmentTime(),
                            appointmentId)) {
                throw new DuplicateResourceException(
                        "The doctor already has an appointment at this time.");
            }
        }

        appointmentMapper.updateEntity(request, appointment);

        try {
            appointment = appointmentRepository.saveAndFlush(appointment);
        } catch (ObjectOptimisticLockingFailureException exception) {
            throw new AppointmentConflictException(
                    "Appointment was modified by another request. "
                            + "Refresh and try again.",
                    exception);
        } catch (DataIntegrityViolationException exception) {
            throw new AppointmentConflictException(
                    "Doctor slot is already booked.", exception);
        }

        if (currentStatus != request.getAppointmentStatus()
                && isNotifiableStatus(request.getAppointmentStatus())) {
            sendAppointmentNotification(
                    appointment,
                    request.getAppointmentStatus());
        }

        return appointmentMapper.toResponse(appointment);
    }

    /**
     * Permanently removes an existing appointment.
     */
    @Override
    public void deleteAppointment(String appointmentId) {
        appointmentRepository.delete(findAppointment(appointmentId));
    }

    private Appointment findAppointment(String appointmentId) {
        return appointmentRepository.findByAppointmentId(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Appointment not found: " + appointmentId));
    }

    private TriageAssessmentResponse requestTriageAssessment(
            String patientId,
            CreateAppointmentRequest request) {

        TriageAssessmentRequest triageRequest =
                TriageAssessmentRequest.builder()
                        .patientId(patientId)
                        .doctorId(request.getDoctorId() == null
                                || request.getDoctorId().isBlank()
                                ? "UNASSIGNED" : request.getDoctorId().trim())
                        .appointmentDate(
                                request.getAppointmentDate())
                        .appointmentTime(
                                request.getAppointmentTime())
                        .symptoms(request.getSymptoms())
                        .build();

        try {
            TriageAssessmentResponse response =
                    triageClient.assessAppointment(triageRequest);

            if (response == null) {
                throw new TriageServiceException(
                        "Triage Service returned an empty response.",
                        false,
                        null);
            }

            validateTriageResponse(response);
            return response;
        } catch (RetryableException exception) {
            throw new TriageServiceException(
                    "Triage Service is unavailable. Appointment was not created.",
                    true,
                    exception);
        } catch (FeignException exception) {
            throw new TriageServiceException(
                    "Triage assessment failed. Appointment was not created.",
                    false,
                    exception);
        }
    }

    private void validateTriageResponse(
            TriageAssessmentResponse response) {

        if (response.getPriority() == null
                || response.getPriority().isBlank()
                || response.getEstimatedWaitTime() == null
                || response.getRecommendedDepartment() == null
                || response.getRecommendedDepartment().isBlank()
                || response.getQueuePosition() == null
                || response.getQueuePosition() < 1) {
            throw new TriageServiceException(
                    "Triage Service returned an invalid response. "
                            + "Appointment was not created.",
                    false,
                    null);
        }
    }

    private void validatePatientExists(String patientId) {
        findPatient(patientId);
    }

    private Patient findPatient(String patientId) {
        return patientRepository.findByPatientId(patientId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Patient not found: " + patientId));
    }

    private void sendAppointmentNotification(
            Appointment appointment,
            AppointmentStatus eventStatus) {

        try {
            Patient patient = findPatient(appointment.getPatientId());
            NotificationRequest notificationRequest =
                    NotificationRequest.builder()
                            .patientId(appointment.getPatientId())
                            .recipientEmail(patient.getEmail())
                            .subject(notificationSubject(eventStatus))
                            .message(notificationMessage(
                                    appointment,
                                    eventStatus))
                            .notificationType("EMAIL")
                            .build();

            notificationClient.createNotification(notificationRequest);
        } catch (RuntimeException exception) {
            log.warn(
                    "Notification failed for appointment {} and status {}: {}",
                    appointment.getAppointmentId(),
                    eventStatus,
                    exception.getMessage());
        }
    }

    private boolean isNotifiableStatus(AppointmentStatus status) {
        return status == AppointmentStatus.CONFIRMED
                || status == AppointmentStatus.CANCELLED
                || status == AppointmentStatus.COMPLETED;
    }

    private String notificationSubject(AppointmentStatus status) {
        return switch (status) {
            case SCHEDULED -> "Appointment Scheduled";
            case CONFIRMED -> "Appointment Confirmed";
            case CANCELLED -> "Appointment Cancelled";
            case COMPLETED -> "Appointment Completed";
        };
    }

    private String notificationMessage(
            Appointment appointment,
            AppointmentStatus status) {

        return String.format(
                "Appointment %s with doctor %s on %s at %s is %s.",
                appointment.getAppointmentId(),
                appointment.getDoctorId(),
                appointment.getAppointmentDate(),
                appointment.getAppointmentTime(),
                status.name().toLowerCase());
    }

    private void validateSlotAvailable(String doctorId,
                                       LocalDate appointmentDate,
                                       java.time.LocalTime appointmentTime) {

        if (appointmentRepository
                .existsByDoctorIdAndAppointmentDateAndAppointmentTime(
                        doctorId,
                        appointmentDate,
                        appointmentTime)) {
            throw new DuplicateResourceException(
                    "Doctor slot is already booked.");
        }
    }

    private void validateFutureDateTime(
            LocalDate appointmentDate,
            java.time.LocalTime appointmentTime) {

        LocalDateTime requestedDateTime =
                LocalDateTime.of(appointmentDate, appointmentTime);

        if (!requestedDateTime.isAfter(LocalDateTime.now())) {
            throw new BusinessValidationException(
                    "Appointment date and time must be in the future.");
        }
    }

    private void validateStatusTransition(
            AppointmentStatus currentStatus,
            AppointmentStatus requestedStatus) {

        boolean validTransition = currentStatus == requestedStatus
                || currentStatus == AppointmentStatus.SCHEDULED
                && (requestedStatus == AppointmentStatus.CONFIRMED
                || requestedStatus == AppointmentStatus.CANCELLED)
                || currentStatus == AppointmentStatus.CONFIRMED
                && (requestedStatus == AppointmentStatus.COMPLETED
                || requestedStatus == AppointmentStatus.CANCELLED);

        if (!validTransition) {
            throw new BusinessValidationException(
                    "Appointment status cannot change from "
                            + currentStatus + " to " + requestedStatus + ".");
        }
    }

    private String generateAppointmentId(Long id) {
        return String.format("APT-%06d", id);
    }
}
