package com.mediqueue.patient_service.controller;

import com.mediqueue.patient_service.dto.request.CreateAppointmentRequest;
import com.mediqueue.patient_service.dto.request.UpdateAppointmentRequest;
import com.mediqueue.patient_service.dto.response.AppointmentResponse;
import com.mediqueue.patient_service.service.AppointmentService;
import com.mediqueue.patient_service.service.PatientAuthorizationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Exposes appointment operations as REST endpoints.
 * The base request mapping keeps appointment URLs consistently versioned.
 */
@RestController
@RequestMapping("/api/v1/appointments")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService appointmentService;
    private final PatientAuthorizationService authorizationService;

    /**
     * Creates an appointment for the user identified by the gateway.
     * The trusted header originates from validated JWT claims.
     */
    @PostMapping
    public ResponseEntity<AppointmentResponse> createAppointment(
            @RequestHeader("X-User-Id") String patientId,
            @RequestHeader("X-User-Role") String roles,
            @Valid @RequestBody CreateAppointmentRequest request) {

        authorizationService.requirePatient(roles);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(appointmentService.createAppointment(
                        patientId,
                        request));
    }

    /**
     * Returns one appointment by its public business identifier.
     */
    @GetMapping("/{appointmentId}")
    public ResponseEntity<AppointmentResponse> getAppointment(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String roles,
            @PathVariable String appointmentId) {
        AppointmentResponse appointment =
                appointmentService.getAppointmentById(appointmentId);
        authorizationService.requireAppointmentAccess(
                userId, roles, appointment);
        return ResponseEntity.ok(appointment);
    }

    /**
     * Returns all appointments or filters them by an optional patient ID.
     */
    @GetMapping
    public ResponseEntity<List<AppointmentResponse>> getAppointments(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String roles,
            @RequestParam(required = false) String patientId) {

        if (authorizationService.hasRole(roles, "PATIENT")) {
            return ResponseEntity.ok(
                    appointmentService.getAppointmentsByPatientId(userId));
        }

        if (authorizationService.hasRole(roles, "DOCTOR")) {
            return ResponseEntity.ok(
                    appointmentService.getAppointmentsByDoctorId(userId));
        }

        authorizationService.requireAdmin(roles);

        if (patientId != null && !patientId.isBlank()) {
            return ResponseEntity.ok(
                    appointmentService.getAppointmentsByPatientId(
                            patientId));
        }

        return ResponseEntity.ok(
                appointmentService.getAllAppointments());
    }

    /**
     * Updates an appointment after scheduling rules are checked.
     */
    @PutMapping("/{appointmentId}")
    public ResponseEntity<AppointmentResponse> updateAppointment(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String roles,
            @PathVariable String appointmentId,
            @Valid @RequestBody UpdateAppointmentRequest request) {
        AppointmentResponse existing =
                appointmentService.getAppointmentById(appointmentId);
        authorizationService.requireAppointmentUpdate(
                userId, roles, existing, request);
        return ResponseEntity.ok(appointmentService.updateAppointment(
                appointmentId, request));
    }

    /**
     * Permanently removes an appointment.
     */
    @DeleteMapping("/{appointmentId}")
    public ResponseEntity<Void> deleteAppointment(
            @RequestHeader("X-User-Role") String roles,
            @PathVariable String appointmentId) {

        authorizationService.requireAdmin(roles);

        appointmentService.deleteAppointment(appointmentId);
        return ResponseEntity.noContent().build();
    }
}
