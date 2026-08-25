package com.mediqueue.triage_service.controller;

import com.mediqueue.triage_service.dto.request.AppointmentTriageRequest;
import com.mediqueue.triage_service.dto.request.AssignDoctorRequest;
import com.mediqueue.triage_service.dto.response.AppointmentTriageResponse;
import com.mediqueue.triage_service.service.TriageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes the service-to-service assessment endpoint used by Patient Service.
 * Its internal path is not included in the API Gateway's public routes.
 */
@RestController
@RequestMapping("/internal/v1/triages")
@RequiredArgsConstructor
public class InternalTriageController {

    private final TriageService triageService;

    /**
     * Runs AI assessment and queue calculation for an appointment.
     */
    @PostMapping("/assessments")
    public ResponseEntity<AppointmentTriageResponse>
    assessAppointment(
            @Valid @RequestBody AppointmentTriageRequest request) {

        return ResponseEntity.ok(
                triageService.assessAppointment(request));
    }

    @PatchMapping("/patients/{patientId}/doctor")
    public ResponseEntity<Void> assignDoctor(
            @PathVariable String patientId,
            @Valid @RequestBody AssignDoctorRequest request) {
        triageService.assignDoctor(patientId, request.getDoctorId());
        return ResponseEntity.noContent().build();
    }
}
