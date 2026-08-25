package com.mediqueue.patient_service.service;

import com.mediqueue.patient_service.dto.request.UpdateAppointmentRequest;
import com.mediqueue.patient_service.dto.response.AppointmentResponse;
import com.mediqueue.patient_service.enums.AppointmentStatus;
import com.mediqueue.patient_service.exception.AuthorizationException;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/** Applies role and ownership rules to Patient Service resources. */
@Service
public class PatientAuthorizationService {

    public void requireAdmin(String roles) {
        if (!hasRole(roles, "ADMIN")) {
            deny("Administrator access is required.");
        }
    }

    public void requirePatient(String roles) {
        if (!hasRole(roles, "PATIENT")) {
            deny("Patient access is required.");
        }
    }

    public void requirePatientProfileAccess(
            String userId, String roles, String patientId) {
        if (hasRole(roles, "ADMIN")) {
            return;
        }
        if (!hasRole(roles, "PATIENT") || !userId.equals(patientId)) {
            deny("You cannot access this patient resource.");
        }
    }

    public void requireAppointmentAccess(
            String userId, String roles, AppointmentResponse appointment) {
        if (hasRole(roles, "ADMIN")) {
            return;
        }
        if (hasRole(roles, "PATIENT")
                && userId.equals(appointment.getPatientId())) {
            return;
        }
        if (hasRole(roles, "DOCTOR")
                && userId.equals(appointment.getDoctorId())) {
            return;
        }
        deny("You cannot access this appointment.");
    }

    public void requireAppointmentUpdate(
            String userId,
            String roles,
            AppointmentResponse appointment,
            UpdateAppointmentRequest request) {
        requireAppointmentAccess(userId, roles, appointment);

        if (hasRole(roles, "ADMIN")) {
            return;
        }

        if (hasRole(roles, "PATIENT")) {
            AppointmentStatus requested = request.getAppointmentStatus();
            if (requested != AppointmentStatus.SCHEDULED
                    && requested != AppointmentStatus.CANCELLED) {
                deny("Patients may reschedule or cancel their own appointments only.");
            }
            return;
        }

        if (hasRole(roles, "DOCTOR")) {
            if (!userId.equals(request.getDoctorId())) {
                deny("Doctors cannot reassign appointments.");
            }
            AppointmentStatus requested = request.getAppointmentStatus();
            if (requested != AppointmentStatus.CONFIRMED
                    && requested != AppointmentStatus.COMPLETED
                    && requested != AppointmentStatus.CANCELLED) {
                deny("Doctors may confirm, complete, or cancel assigned appointments only.");
            }
            return;
        }

        deny("You cannot update this appointment.");
    }

    public boolean hasRole(String roles, String expectedRole) {
        return parseRoles(roles).contains(expectedRole);
    }

    private Set<String> parseRoles(String roles) {
        if (roles == null || roles.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(roles.split(","))
                .map(String::trim)
                .map(String::toUpperCase)
                .map(role -> role.startsWith("ROLE_")
                        ? role.substring(5) : role)
                .collect(Collectors.toUnmodifiableSet());
    }

    private void deny(String message) {
        throw new AuthorizationException(message);
    }
}
